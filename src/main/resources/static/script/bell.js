// The number on the bell in the header: asked for again while the page stays
// open and is being looked at.
const BELL_CHECK_MS = 30_000;

function checkBell() {
    if (document.hidden) {
        return;
    }
    fetch("/notifications/unread")
        .then(response => (response.ok && !response.redirected ? response.json() : null))
        .then(answer => {
            const count = document.querySelector(".bell-count");
            if (answer && count) {
                count.textContent = answer.unread;
                count.hidden = answer.unread === 0;
            }
        })
        .catch(error => console.error("Request failed:", error));
}

setInterval(checkBell, BELL_CHECK_MS);
document.addEventListener("visibilitychange", checkBell);
