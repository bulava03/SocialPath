// The "Report" buttons of posts, comments and user pages. A button tells what
// it reports with data-report, the address to send the form to; all of them
// share one dialog (shared/report.html).

const reportDialog = document.getElementById("report-dialog");
const reportForm = document.getElementById("report-form");
const reportError = document.getElementById("report-error");
let reportButton = null;

function openReport(button) {
    reportButton = button;
    reportForm.reset();
    reportError.textContent = "";
    reportDialog.showModal();
}

/** Sends the form; the dialog stays open with a message when it is refused. */
function sendReport() {
    const send = reportForm.querySelector("button[type='submit']");
    send.disabled = true;
    reportError.textContent = "";

    fetch(reportButton.dataset.report, { method: "POST", body: new FormData(reportForm) })
        .then(async response => {
            if (response.status === 401) {
                window.location.href = "/";
                return;
            }
            if (!response.ok) {
                const answer = await response.json().catch(() => ({}));
                reportError.textContent = answer.error || "Request failed.";
                return;
            }
            reportDialog.close();
            reportButton.textContent = "Reported";
            reportButton.disabled = true;
        })
        .catch(error => {
            console.error("Request failed:", error);
            reportError.textContent = "Could not reach the server. Check your connection and try again.";
        })
        .finally(() => {
            send.disabled = false;
        });
}

reportForm.addEventListener("submit", event => {
    event.preventDefault();
    sendReport();
});
document.getElementById("report-cancel").addEventListener("click", () => reportDialog.close());

// Delegated on document: posts are loaded and replaced all the time.
document.addEventListener("click", event => {
    const button = event.target.closest("[data-report]");
    if (button) {
        openReport(button);
    }
});
