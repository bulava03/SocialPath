package com.socialpath.service.impl;

import com.socialpath.dto.request.ReportForm;
import com.socialpath.dto.response.ReviewTaskView;
import com.socialpath.dto.response.UserSearchResult;
import com.socialpath.entity.BlockPeriod;
import com.socialpath.entity.Publication;
import com.socialpath.entity.Report;
import com.socialpath.entity.ReviewTask;
import com.socialpath.entity.User;
import com.socialpath.exception.ForbiddenOperationException;
import com.socialpath.exception.ResourceNotFoundException;
import com.socialpath.repository.ReportRepository;
import com.socialpath.repository.ReviewTaskRepository;
import com.socialpath.repository.SiteAdminRepository;
import com.socialpath.repository.UserRepository;
import com.socialpath.service.CommentsService;
import com.socialpath.service.ModerationService;
import com.socialpath.service.SessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ModerationServiceImpl implements ModerationService {

    private static final int TASKS_SHOWN = 20;
    private static final int COMMENT_LENGTH = 500;
    private static final String REPEATED = "You have already reported this.";

    private final ReviewTaskRepository tasks;
    private final ReportRepository reports;
    private final SiteAdminRepository siteAdmins;
    private final UserRepository userRepository;
    private final CommentsService commentsService;
    private final SessionService sessionService;

    @Override
    @Transactional
    public void reportPublication(String reporter, Long publicationId, ReportForm form) {
        Publication publication = publicationId == null ? null : commentsService.findById(publicationId);
        if (publication == null) {
            throw new ResourceNotFoundException("This post has been deleted.");
        }
        requireOther(reporter, publication.getAuthorId());
        String comment = commentOf(form);
        if (reports.existsForPublication(publicationId, reporter)) {
            throw new IllegalArgumentException(REPEATED);
        }
        LocalDateTime now = LocalDateTime.now();
        tasks.openForPublication(publicationId, publication.getAuthorId(), now);
        add(tasks.lockOpenForPublication(publicationId), reporter, form, comment, now);
    }

    @Override
    @Transactional
    public void reportUser(String reporter, String login, ReportForm form) {
        User user = requireUser(login);
        requireOther(reporter, user.getLogin());
        String comment = commentOf(form);
        LocalDateTime now = LocalDateTime.now();
        tasks.openForUser(user.getLogin(), now);
        add(tasks.lockOpenForUser(user.getLogin()), reporter, form, comment, now);
    }

    private void add(Long taskId, String reporter, ReportForm form, String comment, LocalDateTime now) {
        if (reports.add(taskId, reporter, form.reason().name(), comment, now) == 0) {
            throw new IllegalArgumentException(REPEATED);
        }
    }

    private static void requireOther(String reporter, String reported) {
        if (reporter.equals(reported)) {
            throw new IllegalArgumentException("You cannot report yourself.");
        }
    }

    /**
     * Checks the form.
     * @param form the form
     * @return the comment, null when there is none
     */
    private static String commentOf(ReportForm form) {
        if (form.reason() == null) {
            throw new IllegalArgumentException("Choose a reason.");
        }
        String comment = form.comment() == null || form.comment().isBlank() ? null : form.comment().strip();
        if (comment == null && form.reason() == Report.Reason.OTHER) {
            throw new IllegalArgumentException("Describe what is wrong.");
        }
        if (comment != null && comment.length() > COMMENT_LENGTH) {
            throw new IllegalArgumentException("The comment is too long: up to 500 characters.");
        }
        return comment;
    }

    // A registration still waiting for its phone code is not an account yet.
    private User requireUser(String login) {
        User user = userRepository.findByLogin(login);
        if (user == null || user.getPendingSince() != null) {
            throw new ResourceNotFoundException("User not found");
        }
        return user;
    }

    @Override
    public List<ReviewTaskView> openTasks(String admin) {
        List<ReviewTask> open = tasks.findOpenOf(admin, Limit.of(TASKS_SHOWN));
        Map<Long, List<ReviewTaskView.Reported>> reported = reports
                .findByTaskIdInOrderById(open.stream().map(ReviewTask::getId).toList()).stream()
                .collect(Collectors.groupingBy(Report::getTaskId,
                        Collectors.mapping(ReviewTaskView.Reported::from, Collectors.toList())));
        Map<String, User> users = userRepository
                .findByLoginIn(open.stream().map(ReviewTask::getUserLogin).distinct().toList()).stream()
                .collect(Collectors.toMap(User::getLogin, Function.identity()));
        return open.stream()
                .map(task -> view(task, users.get(task.getUserLogin()), reported.getOrDefault(task.getId(), List.of())))
                .toList();
    }

    private ReviewTaskView view(ReviewTask task, User user, List<ReviewTaskView.Reported> reported) {
        Publication publication = task.getPublicationId() == null ? null
                : commentsService.findById(task.getPublicationId());
        return new ReviewTaskView(task.getId(), task.getCreatedAt(), UserSearchResult.from(user),
                publication == null ? null : commentsService.loadPublication(publication),
                publication == null ? null : commentsService.placeOf(publication), reported);
    }

    @Override
    public long countOpenTasks(String admin) {
        return tasks.countOpenOf(admin);
    }

    @Override
    @Transactional
    public void decide(String admin, Long taskId, Decision decision, BlockPeriod period) {
        requireAdmin(admin);
        ReviewTask task = tasks.lockOpen(taskId).filter(open -> admin.equals(open.getAssigneeLogin()))
                .orElseThrow(() -> new ForbiddenOperationException("This task is no longer yours"));
        if (task.getKind() == ReviewTask.Kind.PUBLICATION && task.getPublicationId() == null) {
            // Deleted by someone else while the page was open.
            tasks.close(taskId, ReviewTask.Status.GONE.name(), LocalDateTime.now());
            return;
        }
        switch (decision) {
            case DELETE -> {
                if (task.getPublicationId() == null) {
                    throw new IllegalArgumentException("There is no post to delete");
                }
                close(task, ReviewTask.Status.DELETED);
                commentsService.deleteReported(task.getPublicationId());
            }
            case BLOCK -> {
                close(task, ReviewTask.Status.BLOCKED);
                if (task.getPublicationId() != null) {
                    commentsService.deleteReported(task.getPublicationId());
                }
                block(admin, task.getUserLogin(), period);
            }
            case DISMISS -> close(task, ReviewTask.Status.DISMISSED);
        }
    }

    private void close(ReviewTask task, ReviewTask.Status status) {
        tasks.close(task.getId(), status.name(), LocalDateTime.now());
    }

    @Override
    @Transactional
    public void block(String admin, String login, BlockPeriod period) {
        requireAdmin(admin);
        User user = requireUser(login);
        if (siteAdmins.existsByLoginAndActiveTrue(user.getLogin())) {
            throw new ForbiddenOperationException("An administrator cannot be blocked");
        }
        if (period == null) {
            throw new IllegalArgumentException("Choose how long to block for");
        }
        userRepository.updateBan(user.getLogin(), period.from(LocalDateTime.now()));
        sessionService.endAll(user.getLogin());
    }

    @Override
    @Transactional
    public void unblock(String admin, String login) {
        requireAdmin(admin);
        userRepository.updateBan(requireUser(login).getLogin(), null);
    }

    private void requireAdmin(String login) {
        if (!siteAdmins.existsByLoginAndActiveTrue(login)) {
            throw new ForbiddenOperationException("Only an administrator can do this");
        }
    }
}
