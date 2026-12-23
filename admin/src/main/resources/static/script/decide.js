// The forms of decisions: an explanation is asked for when no usual reason
// fits, and a block without an end is confirmed, as it deletes everything.

function update(form) {
    for (const select of form.querySelectorAll("select[data-note]")) {
        const note = form.elements[select.dataset.note];
        const needed = select.value === "OTHER";
        select.required = true;
        note.required = needed;
        note.placeholder = needed ? "Explain it" : "Explanation, optional";
    }
    const forever = form.elements.period?.value === "FOREVER";
    form.querySelector(".forever")?.toggleAttribute("hidden", !forever);
}

for (const form of document.querySelectorAll("form.decide")) {
    update(form);
    form.addEventListener("change", () => update(form));
    // Enter would press the first button, whichever decision it is.
    form.addEventListener("keydown", event => {
        if (event.key === "Enter" && event.target.matches("input")) {
            event.preventDefault();
        }
    });
    form.addEventListener("submit", event => {
        // Only the fields of the chosen decision have to be filled in.
        const blocks = event.submitter?.dataset.blocks !== undefined;
        if (blocks && form.elements.period.value === "FOREVER"
            && !confirm("Block for good and delete everything this user has written?")) {
            event.preventDefault();
        }
    });
    for (const button of form.querySelectorAll("button")) {
        button.addEventListener("click", () => {
            update(form);
            for (const group of form.querySelectorAll("[data-for]")) {
                if (!group.dataset.for.split(" ").includes(button.value)) {
                    group.querySelectorAll("input, select").forEach(field => { field.required = false; });
                }
            }
        });
    }
}
