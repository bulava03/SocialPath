// Reactions to posts and comments. The button likes at once (or takes the
// reaction back); the other kinds open above it under the pointer, on
// keyboard focus, or, where there is no pointer to hover with, on a tap.

const reactionsDialog = document.getElementById("reactions-dialog");
const reactionsPeople = document.getElementById("reactions-people");

/** Sends a request; resolves to the HTML of the answer, or to null when the user has been told of a problem. */
function requestReactions(url, options) {
    return fetch(url, options)
        .then(async response => {
            if (response.status === 401 || response.redirected) {
                window.location.href = "/";
                return null;
            }
            if (!response.ok) {
                const answer = await response.json().catch(() => ({}));
                alert(answer.error || "Request failed.");
                return null;
            }
            return response.text();
        })
        .catch(error => {
            console.error("Request failed:", error);
            alert("Could not reach the server. Check your connection and try again.");
            return null;
        });
}

/** Reacts, or takes the reaction back when there is no kind. */
function react(bar, kind) {
    if (bar.dataset.busy) {
        return;
    }
    bar.dataset.busy = "true";
    const hadFocus = bar.contains(document.activeElement);
    const body = new FormData();
    if (kind) {
        body.append("kind", kind);
    }
    requestReactions(`/reactions/post/${bar.dataset.post}`, { method: "POST", body }).then(html => {
        delete bar.dataset.busy;
        if (html === null) {
            return;
        }
        const template = document.createElement("template");
        template.innerHTML = html;
        const fresh = template.content.querySelector(".reactions");
        bar.replaceWith(fresh);
        if (hadFocus) {
            fresh.querySelector(".react-btn")?.focus({ preventScroll: true });
        }
    });
}

function closeChoices(except) {
    for (const open of document.querySelectorAll(".react.open")) {
        if (open !== except) {
            open.classList.remove("open");
        }
    }
}

function loadPeople(url, before) {
    return requestReactions(before ? `${url}?before=${before}` : url);
}

function openPeople(post) {
    const url = `/reactions/post/${post}`;
    loadPeople(url).then(html => {
        if (html !== null) {
            reactionsPeople.dataset.url = url;
            reactionsPeople.innerHTML = html;
            reactionsDialog.showModal();
        }
    });
}

document.getElementById("reactions-close").addEventListener("click", () => reactionsDialog.close());

reactionsPeople.addEventListener("click", event => {
    const more = event.target.closest("[data-people-before]");
    if (more && !more.disabled) {
        more.disabled = true;
        loadPeople(reactionsPeople.dataset.url, more.dataset.peopleBefore).then(html => {
            if (html === null) {
                more.disabled = false;
            } else {
                more.insertAdjacentHTML("beforebegin", html);
                more.remove();
            }
        });
    }
});

// Delegated on document: posts are loaded and replaced all the time.
document.addEventListener("click", event => {
    const place = event.target.closest(".react");
    closeChoices(place);
    const bar = event.target.closest(".reactions");
    if (!bar) {
        return;
    }
    if (event.target.closest(".reactions-total")) {
        openPeople(bar.dataset.post);
        return;
    }
    const button = event.target.closest(".react button");
    if (!button) {
        return;
    }
    if (button.matches(".react-btn")) {
        if (window.matchMedia("(hover: none)").matches) {
            place.classList.toggle("open");
        } else {
            react(bar, button.dataset.react);
        }
    } else {
        // The chosen one again: take it back.
        react(bar, button.getAttribute("aria-pressed") === "true" ? null : button.dataset.react);
    }
});

document.addEventListener("keydown", event => {
    if (event.key === "Escape") {
        closeChoices();
    }
});
