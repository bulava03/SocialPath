import { expect, test } from "@playwright/test";
import { ADMIN_URL, PASSWORD, newUserSession, post, publish } from "./helpers.js";

test.describe("reports", () => {
    test("a post and its author are reported, each once", async ({ browser }) => {
        const author = await newUserSession(browser);
        await author.page.goto("/user/authorisation");
        await publish(author.page, "Buy my watches");
        await expect(post(author.page, "Buy my watches").getByRole("button", { name: "Report" })).toHaveCount(0);
        await expect(author.page.getByRole("button", { name: "Report user" })).toHaveCount(0);

        const { page, close } = await newUserSession(browser);
        await page.goto(`/user/anotherUserPage?anotherUserLogin=${author.user.login}`);
        const button = post(page, "Buy my watches").getByRole("button", { name: "Report" });
        await button.click();
        await page.getByLabel("Reason").selectOption({ label: "Something else" });
        await page.getByRole("button", { name: "Send report" }).click();
        await expect(page.getByRole("alert")).toHaveText("Describe what is wrong.");
        await page.getByLabel("Comment", { exact: true }).fill("Not again");
        await page.getByRole("button", { name: "Send report" }).click();
        await expect(post(page, "Buy my watches").getByRole("button", { name: "Reported" })).toBeDisabled();

        await page.reload();
        await button.click();
        await page.getByRole("button", { name: "Send report" }).click();
        await expect(page.getByRole("alert")).toHaveText("You have already reported this.");
        await page.getByRole("button", { name: "Cancel" }).click();

        await page.getByRole("button", { name: "Report user" }).click();
        await page.getByRole("button", { name: "Send report" }).click();
        await expect(page.getByRole("button", { name: "Reported" })).toBeDisabled();

        await page.locator("#usericon").click();
        await page.getByRole("link", { name: "My reports" }).click();
        await expect(page.locator(".decision")).toHaveCount(2);
        await expect(page.locator(".decision").filter({ hasText: "Buy my watches" })).toContainText("Not again");
        await expect(page.getByText("Being considered")).toHaveCount(2);

        await author.close();
        await close();
    });

    test("the site has no administrators' pages, and its accounts do not open their server", async ({ browser }) => {
        const { page, user, close } = await newUserSession(browser);
        expect((await page.goto("/admin/tasks")).status()).toBe(404);
        await page.context().clearCookies();
        await page.goto("/decisions");
        await expect(page.getByRole("heading", { name: "Welcome back" })).toBeVisible();

        await page.goto(ADMIN_URL);
        await page.getByLabel("Login").fill(user.login);
        await page.getByLabel("Password").fill(PASSWORD);
        await page.getByRole("button", { name: "Sign in" }).click();
        await expect(page.getByRole("alert")).toContainText("The login or the password is wrong");
        await close();
    });
});
