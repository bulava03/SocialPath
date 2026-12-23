import { expect, test } from "@playwright/test";
import { PASSWORD, appointAdmin, newUserSession, post, publish, removeAdmin } from "./helpers.js";

// Tasks go to any administrator there is, so these tests take turns, and each
// one removes its administrators at the end.
test.describe.configure({ mode: "serial" });

const pageOf = login => `/user/anotherUserPage?anotherUserLogin=${login}`;

async function report(page, button, reason, comment) {
    await button.click();
    await page.getByLabel("Reason").selectOption({ label: reason });
    await page.getByLabel("Comment", { exact: true }).fill(comment);
    await page.getByRole("button", { name: "Send report" }).click();
}

/** The administrator's task with a text, once the distribution has brought it. */
async function task(page, text) {
    const found = page.locator(".task").filter({ hasText: text });
    await expect(async () => {
        await page.goto("/admin/tasks");
        await expect(found).toHaveCount(1, { timeout: 500 });
    }).toPass({ timeout: 20_000 });
    return found;
}

test("a reported post is reviewed and deleted", async ({ browser }) => {
    const author = await newUserSession(browser);
    await author.page.goto("/user/authorisation");
    await publish(author.page, "Buy my watches");
    await expect(post(author.page, "Buy my watches").getByRole("button", { name: "Report" })).toHaveCount(0);

    const reader = await newUserSession(browser);
    await reader.page.goto(pageOf(author.user.login));
    await report(reader.page, post(reader.page, "Buy my watches").getByRole("button", { name: "Report" }),
        "Spam", `Seen it ${author.user.login}`);
    await expect(post(reader.page, "Buy my watches").getByRole("button", { name: "Reported" })).toBeDisabled();
    // Only once.
    await reader.page.reload();
    await report(reader.page, post(reader.page, "Buy my watches").getByRole("button", { name: "Report" }), "Spam", "");
    await expect(reader.page.getByRole("alert")).toHaveText("You have already reported this.");

    const admin = await newUserSession(browser);
    appointAdmin(admin.user.login);
    const reported = await task(admin.page, `Seen it ${author.user.login}`);
    await expect(reported).toContainText("Buy my watches");
    await admin.page.locator("#usericon").click();
    await expect(admin.page.getByRole("link", { name: /Review tasks \(\d+\)/ })).toBeVisible();
    await admin.page.keyboard.press("Escape");
    await reported.getByRole("button", { name: "Delete post" }).click();
    await expect(reported).toHaveCount(0);

    await author.page.reload();
    await expect(post(author.page, "Buy my watches")).toHaveCount(0);

    removeAdmin(admin.user.login);
    await Promise.all([author, reader, admin].map(session => session.close()));
});

test("a reported user is blocked, signed out and told so; the block can be lifted", async ({ browser }) => {
    const rude = await newUserSession(browser);
    const reader = await newUserSession(browser);
    await reader.page.goto(pageOf(rude.user.login));
    await report(reader.page, reader.page.getByRole("button", { name: "Report user" }),
        "Something else", `Rude to ${rude.user.login}`);
    await expect(reader.page.getByRole("button", { name: "Reported" })).toBeDisabled();

    const admin = await newUserSession(browser);
    appointAdmin(admin.user.login);
    const reported = await task(admin.page, `Rude to ${rude.user.login}`);
    await reported.getByLabel("Block for").selectOption({ label: "Forever" });
    await reported.getByRole("button", { name: "Block user" }).click();
    await expect(reported).toHaveCount(0);

    await rude.page.goto("/user/authorisation");
    await expect(rude.page).toHaveURL(/\/$/);
    const signIn = async () => {
        await rude.page.locator("input[name='login']").fill(rude.user.login);
        await rude.page.locator("input[name='password']").fill(PASSWORD);
        await rude.page.locator("form button[type='submit'], form input[type='submit']").first().click();
    };
    await signIn();
    await expect(rude.page.getByText("This account is blocked.")).toBeVisible();

    await admin.page.goto(pageOf(rude.user.login));
    await admin.page.getByRole("button", { name: "Unblock" }).click();
    await expect(admin.page.getByRole("button", { name: "Block", exact: true })).toBeVisible();
    await rude.page.goto("/");
    await signIn();
    await expect(rude.page).toHaveURL(/authorisation/);

    removeAdmin(admin.user.login);
    await Promise.all([rude, reader, admin].map(session => session.close()));
});

test("a removed administrator loses the pages at once, and the tasks to another one", async ({ browser }) => {
    const author = await newUserSession(browser);
    await author.page.goto("/user/authorisation");
    await publish(author.page, "Handed over");
    const reader = await newUserSession(browser);
    const words = `Take it ${author.user.login}`;
    await reader.page.goto(pageOf(author.user.login));
    await report(reader.page, post(reader.page, "Handed over").getByRole("button", { name: "Report" }), "Spam", words);

    const first = await newUserSession(browser);
    appointAdmin(first.user.login);
    await task(first.page, words);
    const second = await newUserSession(browser);
    appointAdmin(second.user.login);
    removeAdmin(first.user.login);

    const answer = await first.page.goto("/admin/tasks");
    expect(answer.status()).toBe(403);
    await expect(first.page.getByText("Access denied")).toBeVisible();
    await first.page.goto(pageOf(author.user.login));
    await expect(post(first.page, "Handed over").getByRole("button", { name: "Delete" })).toHaveCount(0);

    await (await task(second.page, words)).getByRole("button", { name: "Dismiss" }).click();
    await author.page.reload();
    await expect(post(author.page, "Handed over")).toBeVisible();

    removeAdmin(second.user.login);
    await Promise.all([author, reader, first, second].map(session => session.close()));
});
