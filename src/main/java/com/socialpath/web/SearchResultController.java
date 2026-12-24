package com.socialpath.web;

import lombok.RequiredArgsConstructor;
import com.socialpath.entity.Group;
import com.socialpath.entity.User;
import com.socialpath.dto.request.*;
import com.socialpath.dto.response.*;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.*;
import com.socialpath.service.ReactionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;


@Controller
@RequestMapping("/searchResult")
@RequiredArgsConstructor
public class SearchResultController {
    private final GroupService groupService;
    private final UserService userService;
    private final CommentsService commentsService;
    private final ReactionService reactions;
    private final SearchService searchService;
    private final HandleAvatarService handleAvatarService;

    @GetMapping("/getSearchResult")
    public String getSearchResult(@CurrentUser User user, SearchRequest request, Model model) {
        String login = user.getLogin();

        SearchResults searchResult = searchService.searchUsersAndGroups(request.getSearchText(), login);

        model.addAttribute("user", user);
        model = handleAvatarService.handleAvatar(user, model, false);
        model.addAttribute("users", searchResult.users());
        model.addAttribute("groups", searchResult.groups());

        return "searchResult/searchResult";
    }

    @GetMapping("/getUserPage")
    public String getUserPage(FoundedUser foundedUser, Model model) {
        return "redirect:/user/anotherUserPage?anotherUserLogin=" + foundedUser.getAnotherUserLogin();
    }

    @GetMapping("/getGroupPage")
    public String getGroupPage(@CurrentUser User user, FoundedGroup foundedGroup, Model model) {
        Group group = groupService.getGroup(foundedGroup.getGroupId());

        model.addAttribute("group", group);
        model.addAttribute("groupOwner", userService.findByLogin(group.getOwner()));
        model.addAttribute("author", user);
        FeedPage feed = commentsService.loadGroupFeed(group.getId(), null);
        model.addAttribute("publications", reactions.addTo(feed.posts(), user.getLogin()));
        model.addAttribute("nextBefore", feed.nextBefore());
        model.addAttribute("latestActivity", commentsService.latestGroupFeedActivity(group.getId(), user.getLogin()));
        model = handleAvatarService.handleAvatar(user, model, false);
        model = handleAvatarService.handleAvatar(group, model);

        return "group/groupPage";
    }
}
