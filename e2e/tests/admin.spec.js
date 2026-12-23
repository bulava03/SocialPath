import { expect, test } from "@playwright/test";
import {
    ADMIN_URL, PASSWORD, appointAdmin, newUserSession, post, publish, registerUser, removeAdmin, resetAdministration,
} from "./helpers.js";

// Tasks go to any administrator there is, so these tests take turns, and each
// one starts without the administrators and tasks of the others.
test.describe.configure({ mode: "serial" });
test.beforeEach(resetAdministration);

const ADMIN_PASSWORD = "quite a long password";
// The smallest possible picture.
const PHOTO = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
    "base64");

const reportPost = (session, id, comment) => session.page.request.post(`/reports/post/${id}`,
    { form: { reason: "SPAM", comment } });

/** Someone who administers the site and has signed in to its admin server. */
async function newAdmin(browser) {
    const context = await browser.newContext();
    const page = await context.newPage();
    const { login } = await registerUser(page.request);
    const code = appointAdmin(login);
    await page.goto(ADMIN_URL);
    await page.getByRole("link", { name: "Choose a password" }).click();
    await page.getByLabel("Login").fill(login);
    await page.getByLabel("One-time code").fill(code);
    await page.getByLabel("New password").fill(ADMIN_PASSWORD);
    await page.getByLabel("Repeat the password").fill(ADMIN_PASSWORD);
    await page.getByRole("button", { name: "Save and sign in" }).click();
    await expect(page.getByRole("heading", { name: "Review tasks" })).toBeVisible();
    return { page, login, close: () => context.close() };
}

/** The administrator's task with a text, once the distribution has brought it. */
async function task(page, text) {
    const found = page.locator(".task").filter({ hasText: text });
    await expect(async () => {
        await page.goto(ADMIN_URL);
        await expect(found).toHaveCount(1, { timeout: 500 });
    }).toPass({ timeout: 20_000 });
    return found;
}

test("a reported post is deleted with its photo, and comes back after an appeal", async ({ browser }) => {
    test.slow();
    const author = await newUserSession(browser);
    const published = await author.page.request.post("/comments/addUserPublication", {
        multipart: { text: "Buy my watches", media: { name: "a.png", mimeType: "image/png", buffer: PHOTO } },
    });
    const { id } = await published.json();
    const reader = await newUserSession(browser);
    await reader.page.request.post("/comments/addCommentUser", { multipart: { idPublication: String(id), text: "How much?" } });
    const words = `Seen it ${author.user.login}`;
    expect((await reportPost(reader, id, words)).ok()).toBeTruthy();

    const first = await newAdmin(browser);
    const reported = await task(first.page, words);
    await expect(reported).toContainText("Buy my watches");
    // Photos are loaded when they come into view.
    await reported.getByAltText("Photo").scrollIntoViewIfNeeded();
    await expect.poll(() => reported.getByAltText("Photo").evaluate(image => image.naturalWidth)).toBeGreaterThan(0);
    const photo = await author.page.request.get("/user/authorisation")
        .then(async response => (await response.text()).match(/\/images\/[a-f0-9-]+\.png/)[0]);
    const photoStatus = async () => (await author.page.request.get(photo)).status();
    expect(await photoStatus()).toBe(200);

    await reported.getByRole("button", { name: "Delete post" }).click();
    await expect(reported).toHaveCount(0);
    const { page } = author;
    await page.goto("/user/authorisation");
    await expect(post(page, "Buy my watches")).toHaveCount(0);
    expect(await photoStatus(), "nobody sees the photo by its address either").toBe(404);

    await expect(page.locator(".bell-count")).toHaveText("1");
    await page.getByRole("link", { name: "Notifications" }).click();
    await page.getByRole("link", { name: "Appeal", exact: true }).click();
    await expect(page.getByText(/It can be restored until/)).toBeVisible();
    await page.getByLabel("Why is the decision wrong?").fill("They are my own watches");
    await page.getByRole("button", { name: "Send appeal" }).click();

    const second = await newAdmin(browser);
    const appeal = second.page.locator(".task").filter({ hasText: "They are my own watches" });
    await expect(async () => {
        await second.page.goto(`${ADMIN_URL}/appeals`);
        await expect(appeal).toHaveCount(1, { timeout: 500 });
    }).toPass({ timeout: 20_000 });
    await expect(appeal.getByAltText("Photo")).toBeVisible();
    await appeal.getByLabel("Conclusion").fill("Selling a watch once is not spam");
    await appeal.getByRole("button", { name: "Mistaken, restore the post" }).click();
    await expect(appeal).toHaveCount(0);

    await page.goto("/user/authorisation");
    await expect(post(page, "Buy my watches")).toBeVisible();
    await expect(post(page, "How much?")).toBeVisible();
    expect(await photoStatus()).toBe(200);
    await page.goto("/decisions");
    await expect(page.getByRole("heading", { name: /and restored on/ })).toBeVisible();

    await Promise.all([author, reader, first, second].map(session => session.close()));
});

test("when the post above is deleted, the report and the appeal about its comment are closed", async ({ browser }) => {
    test.slow();
    const owner = await newUserSession(browser);
    const commenter = await newUserSession(browser);
    const reader = await newUserSession(browser);
    const { id } = await (await owner.page.request.post("/comments/addUserPublication",
        { multipart: { text: "Discussion" } })).json();
    const comment = async text => (await (await commenter.page.request.post("/comments/addCommentUser",
        { multipart: { idPublication: String(id), text } })).json()).id;
    const words = `Rude there ${commenter.user.login}`;
    await reportPost(reader, await comment("A rude comment"), words);
    const waiting = await comment("Another comment");

    const admin = await newAdmin(browser);
    await (await task(admin.page, words)).getByRole("button", { name: "Delete post" }).click();
    await reportPost(reader, waiting, "This one as well");
    const { page } = commenter;
    await page.goto("/decisions");
    await page.getByText("Appeal", { exact: true }).click();
    await page.getByLabel("Why is the decision wrong?").fill("It was a joke");
    await page.getByRole("button", { name: "Send appeal" }).click();
    await expect(page.getByText("The appeal is being considered.")).toBeVisible();

    // Its author deletes the post with everything under it.
    await owner.page.request.post("/comments/removeCommentUser", { form: { idComment: String(id) } });
    await expect(async () => {
        await page.goto("/decisions");
        await expect(page.getByText("The appeal is closed.")).toBeVisible({ timeout: 500 });
        await reader.page.goto("/reports");
        await expect(reader.page.getByText("Closed: the post or comment it was under has been deleted"))
            .toBeVisible({ timeout: 500 });
    }).toPass({ timeout: 20_000 });
    // The text stays until its time comes.
    await expect(page.getByText("A rude comment")).toBeVisible();
    await expect(reader.page.getByText("Measures have been taken")).toBeVisible();

    await Promise.all([owner, commenter, reader, admin].map(session => session.close()));
});

/** Fills in the appeal form that is on the page and sends it. */
async function sendAppeal(page, button, text) {
    await page.getByText(button, { exact: true }).first().click();
    await page.getByLabel("Why is the decision wrong?").first().fill(text);
    await page.getByRole("button", { name: "Send appeal" }).first().click();
    await expect(page.getByText("The appeal is being considered.")).toBeVisible();
}

/** Answers an appeal once it has come to an administrator. */
async function answerAppeal(page, text, conclusion, button) {
    const appeal = page.locator(".task").filter({ hasText: text });
    await expect(async () => {
        await page.goto(`${ADMIN_URL}/appeals`);
        await expect(appeal).toHaveCount(1, { timeout: 500 });
    }).toPass({ timeout: 20_000 });
    await appeal.getByLabel("Conclusion").fill(conclusion);
    await appeal.getByRole("button", { name: button }).click();
    await expect(appeal).toHaveCount(0);
}

test("a block without an end is final once three administrators agree on it", async ({ browser }) => {
    test.slow();
    const rude = await newUserSession(browser);
    const reader = await newUserSession(browser);
    const words = `Rude to ${rude.user.login}`;
    await reader.page.request.post(`/reports/user/${rude.user.login}`, { form: { reason: "ABUSE", comment: words } });
    const first = await newAdmin(browser);
    const reported = await task(first.page, words);
    await expect(reported.getByRole("region", { name: "Earlier punishments" })).toContainText("None.");
    await reported.getByLabel("Reason for blocking").selectOption({ label: "Something else" });
    await reported.getByLabel("Explanation for blocking").fill("Threatens people");
    await reported.getByLabel("Block for").selectOption({ label: "Forever" });
    first.page.on("dialog", dialog => dialog.accept());
    await reported.getByRole("button", { name: "Block user" }).click();
    await expect(reported).toHaveCount(0);

    // Signing in works, but every page leads to the block.
    const { page } = rude;
    await page.context().clearCookies();
    await page.goto("/");
    await page.locator("#login").fill(rude.user.login);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Sign in" }).click();
    await expect(page).toHaveURL(/\/decisions$/);
    await expect(page.getByRole("heading", { name: "Your account is blocked permanently" })).toBeVisible();
    await expect(page.getByText("Threatens people").first()).toBeVisible();
    await page.goto("/group/getGroupCreationForm");
    await expect(page).toHaveURL(/\/decisions$/);
    expect((await page.request.post("/comments/addUserPublication", { multipart: { text: "Hi" } })).status()).toBe(403);
    await page.getByRole("link", { name: "Notifications" }).click();
    await expect(page.getByText("Your account was blocked", { exact: true })).toBeVisible();
    await page.getByRole("link", { name: "Decisions" }).click();

    await sendAppeal(page, "Appeal", "It was a joke");
    const second = await newAdmin(browser);
    await answerAppeal(second.page, "It was a joke", "It was not", "The decision was right");
    await page.reload();
    await sendAppeal(page, "Appeal once more", "It really was");
    // Neither of the two may answer it.
    const third = await newAdmin(browser);
    await answerAppeal(third.page, "It really was", "It really was not", "The decision was right");

    await page.reload();
    await expect(page.getByText("Three administrators have considered this decision")).toBeVisible();
    await expect(page.getByText("It really was not")).toBeVisible();
    await expect(page.getByRole("link", { name: "My reports" })).toHaveCount(0);
    await page.goto("/reports");
    await expect(page.getByText("Three administrators have considered this decision")).toBeVisible();

    await Promise.all([rude, reader, first, second, third].map(session => session.close()));
});

test("an accepted appeal lifts a block, and the bell tells about it", async ({ browser }) => {
    test.slow();
    const { page, user, close } = await newUserSession(browser);
    const first = await newAdmin(browser);
    await first.page.goto(`${ADMIN_URL}/users?login=${user.login}`);
    await first.page.getByLabel("Reason for blocking").selectOption({ label: "Too many violations" });
    await first.page.getByLabel("Block for").selectOption({ label: "1 week" });
    await first.page.getByRole("button", { name: "Block", exact: true }).click();
    await expect(first.page.getByRole("button", { name: "Unblock" })).toBeVisible();

    await page.goto("/user/authorisation");
    await expect(page.getByRole("heading", { name: /^Your account is blocked until .* \(UTC\)$/ }).first()).toBeVisible();
    await expect(page.getByText("After that the account opens by itself.")).toBeVisible();
    await sendAppeal(page, "Appeal", "It was a mistake");
    const second = await newAdmin(browser);
    await answerAppeal(second.page, "It was a mistake", "So it was", "Mistaken, lift the block");

    await page.goto("/user/authorisation");
    await expect(page).toHaveURL(/authorisation/);
    await expect(page.locator(".bell-count")).toHaveText("2");
    await page.getByRole("link", { name: "Notifications" }).click();
    await page.getByRole("link", { name: "Your appeal was accepted: the decision was mistaken" }).click();
    await expect(page).toHaveURL(/\/decisions#decision-\d+$/);
    await expect(page.getByText("So it was")).toBeVisible();
    await expect(page.locator(".bell-count")).toBeHidden();

    await Promise.all([close(), first.close(), second.close()]);
});

test("a block can be lifted without an appeal, and appealed against afterwards", async ({ browser }) => {
    const user = await newUserSession(browser);
    const admin = await newAdmin(browser);
    await admin.page.getByRole("link", { name: "Users" }).click();
    await admin.page.getByLabel("Login").fill(user.user.login);
    await admin.page.getByRole("button", { name: "Find" }).click();
    await admin.page.getByLabel("Reason for blocking").selectOption({ label: "Too many violations" });
    await admin.page.getByRole("button", { name: "Block", exact: true }).click();
    await admin.page.getByRole("button", { name: "Unblock" }).click();
    await expect(admin.page.getByText("Not blocked")).toBeVisible();

    await user.page.goto("/decisions");
    await expect(user.page.getByRole("heading", { name: /the block was lifted/ })).toBeVisible();
    await user.page.getByText("Appeal", { exact: true }).click();
    await user.page.getByLabel("Why is the decision wrong?").fill("I did nothing");
    await user.page.getByRole("button", { name: "Send appeal" }).click();
    await expect(user.page.getByText("The appeal is being considered.")).toBeVisible();

    await user.close();
    await admin.close();
});

test("any post can be deleted from its author's page, and restored there", async ({ browser }) => {
    const author = await newUserSession(browser);
    await author.page.goto("/user/authorisation");
    await publish(author.page, "Never reported");
    const admin = await newAdmin(browser);
    await admin.page.goto(`${ADMIN_URL}/users?login=${author.user.login}`);
    await admin.page.locator(".task").filter({ hasText: "Never reported" })
        .getByRole("button", { name: "Delete" }).click();
    await expect(admin.page.getByText("Nothing published.")).toBeVisible();
    await author.page.reload();
    await expect(post(author.page, "Never reported")).toHaveCount(0);

    await admin.page.getByRole("button", { name: "Restore post" }).click();
    await expect(admin.page.getByText(/restored on/)).toBeVisible();
    await author.page.reload();
    await expect(post(author.page, "Never reported")).toBeVisible();

    await author.close();
    await admin.close();
});

test("a removed administrator is out at once, and the tasks go to another one", async ({ browser }) => {
    const author = await newUserSession(browser);
    await author.page.goto("/user/authorisation");
    await publish(author.page, "Handed over");
    const id = await post(author.page, "Handed over").getAttribute("id");
    const reader = await newUserSession(browser);
    const words = `Take it ${author.user.login}`;
    await reportPost(reader, id, words);

    const first = await newAdmin(browser);
    await task(first.page, words);
    const second = await newAdmin(browser);
    removeAdmin(first.login);
    await first.page.reload();
    await expect(first.page.getByRole("heading", { name: "Sign in" })).toBeVisible();

    // The second one signs out and in again, now with the password.
    await second.page.getByRole("button", { name: "Log out" }).click();
    await second.page.getByLabel("Login").fill(second.login);
    await second.page.getByLabel("Password").fill(ADMIN_PASSWORD);
    await second.page.getByRole("button", { name: "Sign in" }).click();
    await (await task(second.page, words)).getByRole("button", { name: "Dismiss" }).click();
    await expect(second.page.locator(".task").filter({ hasText: words })).toHaveCount(0);
    await author.page.reload();
    await expect(post(author.page, "Handed over")).toBeVisible();

    await Promise.all([author, reader, first, second].map(session => session.close()));
});

test("the administrator sees earlier punishments, and a permanent block takes every post away", async ({ browser }) => {
    test.slow();
    const author = await newUserSession(browser);
    const admin = await newAdmin(browser);
    const words = ["First", "Second"].map(word => `${word} by ${author.user.login}`);
    for (const text of words) {
        await author.page.request.post("/comments/addUserPublication", { multipart: { text } });
    }
    const { page } = admin;
    await page.goto(`${ADMIN_URL}/users?login=${author.user.login}`);
    const post = page.locator(".task").filter({ hasText: words[0] });
    await post.getByLabel("Reason for deleting").selectOption({ label: "Something else" });
    await post.getByRole("button", { name: "Delete" }).click();
    // No usual reason fits, so there has to be an explanation.
    await expect(post.getByLabel("Explanation for deleting")).toBeFocused();
    await post.getByLabel("Explanation for deleting").fill("Sells tickets");
    await post.getByRole("button", { name: "Delete" }).click();
    const record = page.getByRole("region", { name: "Earlier punishments" });
    await expect(record.getByRole("row", { name: "Deleted posts 1 1" })).toBeVisible();

    page.on("dialog", dialog => dialog.accept());
    await page.getByLabel("Block for").selectOption({ label: "Forever" });
    await expect(page.getByText("Everything the user has written will be deleted")).toBeVisible();
    await page.getByLabel("Reason for blocking").selectOption({ label: "Too many violations" });
    await page.getByRole("button", { name: "Block", exact: true }).click();
    await expect(page.getByText("Nothing published.")).toBeVisible();

    await author.page.goto("/decisions");
    await expect(author.page.getByText("Closed with the permanent block of the account")).toBeVisible();
    // Only the block itself is left to appeal against.
    await expect(author.page.getByText("Appeal", { exact: true })).toHaveCount(1);

    await page.getByRole("button", { name: "Unblock" }).click();
    await expect(page.getByText(words[1])).toBeVisible();
    await Promise.all([author.close(), admin.close()]);
});
