// The appearance tab. Choosing a theme saves it and repaints the page at
// once. The user's own theme is shown while it is being made: the server
// works its colors out (AppearanceController.preview), and only "Save my
// theme" keeps them.
(function () {
    const section = document.getElementById("appearance");
    if (!section) {
        return;
    }
    const byId = id => document.getElementById(id);
    let tried = 0;
    let photoUrl = null;

    function pageStyle() {
        let style = byId("page-theme");
        if (!style) {
            style = document.createElement("style");
            style.id = "page-theme";
            document.head.append(style);
        }
        return style;
    }

    function showError(text) {
        byId("theme-error").textContent = text;
    }

    // The page the server answers with holds both the new styles and the new state of the forms.
    async function choose() {
        const data = new URLSearchParams(new FormData(byId("theme-form")));
        const focused = document.activeElement && document.activeElement.id;
        const mine = ++tried;
        try {
            const response = await fetch(byId("theme-form").action, { method: "POST", body: data });
            if (!response.ok || response.redirected && !response.url.includes("/security/")) {
                throw new Error();
            }
            const html = await response.text();
            if (mine !== tried) {
                return;
            }
            const page = new DOMParser().parseFromString(html, "text/html");
            const style = page.getElementById("page-theme");
            pageStyle().media = style ? style.media : "all";
            pageStyle().textContent = style ? style.textContent : "";
            section.replaceChildren(...page.getElementById("appearance").childNodes);
            showRows();
            if (focused && byId(focused)) {
                byId(focused).focus();
            }
        } catch (e) {
            showError("The theme could not be saved. Try again.");
        }
    }

    // Only the rows the chosen background needs.
    function showRows() {
        const background = byId("custom-form").querySelector("[name=background]:checked").value;
        section.querySelectorAll("[data-for]").forEach(row => {
            row.hidden = row.dataset.for !== background;
        });
    }

    async function preview() {
        const form = byId("custom-form");
        const data = new FormData(form);
        data.delete("photo");
        const mine = ++tried;
        const response = await fetch("/security/appearance/preview?" + new URLSearchParams(data)).catch(() => null);
        // Only the latest answer counts: a slider asks many times.
        if (!response || !response.ok || mine !== tried) {
            return;
        }
        let css = await response.text();
        if (mine !== tried) {
            return;
        }
        if (photoUrl && data.get("background") === "PHOTO") {
            css += ";--page-image:url('" + photoUrl + "');--page-filter:none";
        }
        pageStyle().media = "all";
        pageStyle().textContent = ":root{" + css + "}";
        byId("theme-CUSTOM").closest(".theme-choice").querySelector(".theme-picture").style.cssText = css;
        byId("undo-theme").hidden = false;
    }

    section.addEventListener("change", event => {
        const input = event.target;
        if (input.name === "theme") {
            byId("theme-device").checked = false;
            choose();
        } else if (input.id === "theme-device") {
            choose();
        } else if (input.name === "photo") {
            URL.revokeObjectURL(photoUrl);
            photoUrl = input.files[0] ? URL.createObjectURL(input.files[0]) : null;
            preview();
        } else if (input.name === "background") {
            showRows();
            preview();
        } else if (input.name === "dark") {
            preview();
        }
    });

    // Colors and sliders repaint while they are being moved.
    section.addEventListener("input", event => {
        const input = event.target;
        const dots = input.closest("[data-colors]");
        if (dots) {
            const color = byId(dots.dataset.colors);
            if (input !== color) {
                color.value = input.value;
            }
            dots.querySelectorAll(".theme-dot input").forEach(dot => {
                dot.checked = dot.value === color.value;
            });
            preview();
        } else if (input.type === "range") {
            const output = input.parentElement.querySelector("output");
            output.textContent = input.value + output.dataset.unit;
            preview();
        }
    });

    section.addEventListener("click", event => {
        if (event.target.id === "undo-theme") {
            window.location.assign("/security/appearance");
        }
    });

    showRows();
})();
