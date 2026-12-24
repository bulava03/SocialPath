import { expect, test } from "@playwright/test";
import { createGroup, newUserSession, post, publish } from "./helpers.js";

const total = (page, text) => post(page, text).locator(":scope > .reactions .reactions-total");
const own = (page, text) => post(page, text).locator(":scope > .reactions .react-btn");

test.describe("reactions", () => {
    test("a post is liked, the kind is changed, and its author sees who it was", async ({ browser }) => {
        const author = await newUserSession(browser);
        const reader = await newUserSession(browser, { firstName: "Robin" });
        await author.page.goto("/user/authorisation");
        await publish(author.page, "Good news");

        const { page } = reader;
        await page.goto(`/user/anotherUserPage?anotherUserLogin=${author.user.login}`);
        await expect(total(page, "Good news")).toHaveCount(0);
        await own(page, "Good news").click();
        await expect(own(page, "Good news")).toHaveAttribute("aria-pressed", "true");
        await expect(total(page, "Good news")).toHaveAccessibleName("Reactions: Like: 1");

        // The other kinds open under the pointer.
        await own(page, "Good news").hover();
        await post(page, "Good news").getByRole("button", { name: "React: Wow" }).click();
        await expect(own(page, "Good news")).toHaveText("Wow");
        await page.reload();
        await expect(own(page, "Good news")).toHaveText("Wow");

        await author.page.reload();
        await expect(own(author.page, "Good news")).toHaveText("Like");
        await total(author.page, "Good news").click();
        const dialog = author.page.getByRole("dialog", { name: "Reactions" });
        const person = dialog.getByRole("link", { name: /^Robin .*Wow$/ });
        await expect(person).toHaveAttribute("href", new RegExp(reader.user.login));
        await dialog.getByRole("button", { name: "Close" }).click();

        await own(page, "Good news").click();
        await expect(total(page, "Good news")).toHaveCount(0);
        await Promise.all([author.close(), reader.close()]);
    });

    test("the kinds can be reached with the keyboard", async ({ browser }) => {
        const { page, close } = await newUserSession(browser);
        await page.goto("/user/authorisation");
        await publish(page, "My own");
        await own(page, "My own").focus();
        // Coming to the button with the keyboard opens the kinds.
        await page.keyboard.press("Shift+Tab");
        await page.keyboard.press("Tab");
        await page.keyboard.press("Tab");
        await page.keyboard.press("Tab");
        await expect(post(page, "My own").getByRole("button", { name: "React: Love" })).toBeFocused();
        await page.keyboard.press("Enter");
        await expect(own(page, "My own")).toHaveText("Love");
        await close();
    });

    test("in a group only its members react", async ({ browser }) => {
        const owner = await newUserSession(browser);
        await createGroup(owner.page, `Readers ${owner.user.login}`);
        await publish(owner.page, "For members");
        await own(owner.page, "For members").click();
        await expect(total(owner.page, "For members")).toHaveText("1");
        const id = await post(owner.page, "For members").getAttribute("id");
        const groupId = await owner.page.locator("#publications").getAttribute("data-target");

        const guest = await newUserSession(browser);
        await guest.page.goto(`/searchResult/getGroupPage?groupId=${groupId}`);
        await expect(total(guest.page, "For members")).toHaveText("1");
        await expect(own(guest.page, "For members")).toHaveCount(0);
        const answer = await guest.page.request.post(`/reactions/post/${id}`, { form: { kind: "LIKE" } });
        expect(answer.status()).toBe(403);
        await Promise.all([owner.close(), guest.close()]);
    });
});
