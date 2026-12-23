import { expect, test } from "@playwright/test";
import {
    ADMIN_URL, PASSWORD, appointAdmin, newUserSession, post, publish, registerUser, removeAdmin, removeAllAdmins,
} from "./helpers.js";

// Tasks go to any administrator there is, so these tests take turns, and each
// one starts without the administrators of the others.
test.describe.configure({ mode: "serial" });
test.beforeEach(removeAllAdmins);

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

test("a reported post is seen with its photo and deleted", async ({ browser }) => {
    test.slow();
    const author = await newUserSession(browser);
    const published = await author.page.request.post("/comments/addUserPublication", {
        multipart: { text: "Buy my watches", media: { name: "a.png", mimeType: "image/png", buffer: PHOTO } },
    });
    const reader = await newUserSession(browser);
    const words = `Seen it ${author.user.login}`;
    expect((await reportPost(reader, (await published.json()).id, words)).ok()).toBeTruthy();

    const admin = await newAdmin(browser);
    const reported = await task(admin.page, words);
    await expect(reported).toContainText("Buy my watches");
    await expect.poll(() => reported.getByAltText("Photo").evaluate(image => image.naturalWidth)).toBeGreaterThan(0);
    const photo = await author.page.request.get("/user/authorisation")
        .then(async response => (await response.text()).match(/\/images\/[a-f0-9-]+\.png/)[0]);

    await reported.getByRole("button", { name: "Delete post" }).click();
    await expect(reported).toHaveCount(0);
    await author.page.goto("/user/authorisation");
    await expect(post(author.page, "Buy my watches")).toHaveCount(0);
    // The site removes the file itself, every ten seconds.
    await expect.poll(async () => (await author.page.request.get(photo)).status(), { timeout: 20_000 }).toBe(404);

    await Promise.all([author, reader, admin].map(session => session.close()));
});

test("a reported user is blocked, signed out and told so; the block can be lifted", async ({ browser }) => {
    const rude = await newUserSession(browser);
    const reader = await newUserSession(browser);
    const words = `Rude to ${rude.user.login}`;
    await reader.page.request.post(`/reports/user/${rude.user.login}`, { form: { reason: "ABUSE", comment: words } });

    const admin = await newAdmin(browser);
    const reported = await task(admin.page, words);
    await reported.getByLabel("Block for").selectOption({ label: "Forever" });
    await reported.getByRole("button", { name: "Block user" }).click();
    await expect(reported).toHaveCount(0);

    await rude.page.goto("/user/authorisation");
    await expect(rude.page).toHaveURL(/\/$/);
    const signIn = async () => (await rude.page.request.post("/auth/login",
        { form: { login: rude.user.login, password: PASSWORD } })).text();
    expect(await signIn()).toContain("This account is blocked.");

    await admin.page.getByRole("link", { name: "Users" }).click();
    await admin.page.getByLabel("Login").fill(rude.user.login);
    await admin.page.getByRole("button", { name: "Find" }).click();
    await admin.page.getByRole("button", { name: "Unblock" }).click();
    await expect(admin.page.getByText("Not blocked")).toBeVisible();
    expect(await signIn()).not.toContain("This account is blocked.");

    await Promise.all([rude, reader, admin].map(session => session.close()));
});

test("any post can be deleted from its author's page", async ({ browser }) => {
    const author = await newUserSession(browser);
    await author.page.goto("/user/authorisation");
    await publish(author.page, "Never reported");
    const admin = await newAdmin(browser);
    await admin.page.goto(`${ADMIN_URL}/users?login=${author.user.login}`);
    await admin.page.locator(".task").filter({ hasText: "Never reported" })
        .getByRole("button", { name: "Delete" }).click();
    await expect(admin.page.getByText("Nothing published.")).toBeVisible();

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
