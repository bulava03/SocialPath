import { test, expect } from "@playwright/test";
import { newUserSession, signIn } from "./helpers.js";

/** A colour of the page, as layout.css or the theme sets it. */
const color = (page, name) => page.evaluate(
    variable => getComputedStyle(document.documentElement).getPropertyValue(variable).trim(), name);

const choice = (page, name) => page.getByRole("radio", { name, exact: true });

test.describe("appearance", () => {
    test("a theme is applied at once, on every page and on every device", async ({ browser }) => {
        const { page, user, close } = await newUserSession(browser);
        await page.goto("/security/password");
        await page.getByRole("navigation", { name: "Settings" }).getByRole("link", { name: "Appearance" }).click();
        await expect(page).toHaveURL("/security/appearance");
        await expect(choice(page, "Classic")).toBeChecked();
        expect(await color(page, "--brand")).toBe("#e37f22");

        await choice(page, "Dark").check();
        await expect.poll(() => color(page, "--text")).toBe("#e8eaed");
        await expect(choice(page, "Dark")).toBeChecked();

        await page.goto("/user/authorisation");
        expect(await color(page, "--text")).toBe("#e8eaed");
        await page.goto("/no-such-page");
        expect(await color(page, "--text")).toBe("#e8eaed");

        const second = await (await browser.newContext()).newPage();
        await signIn(second, user.login);
        await second.goto("/user/authorisation");
        expect(await color(second, "--text")).toBe("#e8eaed");
        await second.context().close();

        // The sign-in page belongs to nobody yet.
        await page.context().clearCookies();
        await page.goto("/");
        expect(await color(page, "--text")).toBe("#262626");
        await close();
    });

    test("the page can follow the device, and the theme chosen before comes back", async ({ browser }) => {
        const { page, close } = await newUserSession(browser);
        await page.emulateMedia({ colorScheme: "dark" });
        await page.goto("/security/appearance");
        await choice(page, "Ocean").check();
        await expect.poll(() => color(page, "--brand")).toBe("#0f7490");

        const device = page.getByRole("checkbox", { name: "Same as my device" });
        await device.check();
        await expect.poll(() => color(page, "--brand")).toBe("#f0943c");
        await page.emulateMedia({ colorScheme: "light" });
        expect(await color(page, "--brand")).toBe("#e37f22");

        await device.uncheck();
        await expect.poll(() => color(page, "--brand")).toBe("#0f7490");
        await expect(choice(page, "Ocean")).toBeChecked();
        await close();
    });

    test("the own theme is shown while it is made and kept only when saved", async ({ browser }) => {
        const { page, close } = await newUserSession(browser);
        await page.goto("/security/appearance");
        await expect(page.getByRole("heading", { name: "Make it yours" })).toBeHidden();
        await choice(page, "My theme").check();
        await expect(page.getByRole("heading", { name: "Make it yours" })).toBeVisible();

        await choice(page, "Light").check();
        await choice(page, "Violet").check();
        await choice(page, "One color").check();
        await choice(page, "Sand").check();
        await expect.poll(() => color(page, "--page-color")).toBe("#d9cbb3");
        expect(await color(page, "--brand")).toBe("#7a62c9");

        await page.getByRole("button", { name: "Undo changes" }).click();
        await expect.poll(() => color(page, "--brand")).toBe("#4fb3a5");

        await choice(page, "Violet").check();
        await page.locator("#cornerRadius").fill("4");
        await page.getByRole("button", { name: "Save my theme" }).click();
        await expect(page.locator(".form-notice")).toHaveText("Your theme has been saved.");
        await page.goto("/user/authorisation");
        expect(await color(page, "--brand")).toBe("#7a62c9");
        expect(await color(page, "--radius")).toBe("4px");

        // Another theme does not erase it.
        await page.goto("/security/appearance");
        await choice(page, "Rose").check();
        await expect.poll(() => color(page, "--brand")).toBe("#b83260");
        await choice(page, "My theme").check();
        await expect.poll(() => color(page, "--brand")).toBe("#7a62c9");
        await close();
    });

    test("the own theme takes a photo, and refuses a file that is not one", async ({ browser }) => {
        const { page, close } = await newUserSession(browser);
        await page.goto("/security/appearance");
        await choice(page, "My theme").check();
        await choice(page, "My photo").check();
        await page.getByLabel("Photo", { exact: true })
            .setInputFiles({ name: "photo.jpg", mimeType: "image/jpeg", buffer: Buffer.from("not a photo") });
        await page.getByRole("button", { name: "Save my theme" }).click();
        await expect(page.locator("#theme-error")).toContainText("Unsupported image format");

        await choice(page, "My photo").check();
        await page.getByLabel("Photo", { exact: true }).setInputFiles("fixtures/rotated-photo.heic");
        await page.getByRole("button", { name: "Save my theme" }).click();
        await expect(page.locator(".form-notice")).toHaveText("Your theme has been saved.");
        const image = await color(page, "--page-image");
        const id = image.match(/\/images\/[\w-]+\.jpg/)[0];
        expect((await page.request.get(id)).status()).toBe(200);
        await close();
    });
});
