// Renders the database diagrams in the README, docs/db-schema*.html, to PNG at
// twice the size, for sharp text. Run from e2e/:
//   npm run db-schema
import { chromium } from "@playwright/test";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const DOCS = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../../docs");

const browser = await chromium.launch();
try {
    const page = await browser.newPage({ deviceScaleFactor: 2, viewport: { width: 1400, height: 1000 } });
    for (const name of ["db-schema", "db-schema-admin"]) {
        await page.goto(pathToFileURL(path.join(DOCS, `${name}.html`)).href);
        // The page lays out the tables first, then draws the relations between them.
        await page.waitForFunction(() => window.done === 1);
        await page.locator("#c").screenshot({ path: path.join(DOCS, `${name}.png`) });
        console.log(`saved docs/${name}.png`);
    }
} finally {
    await browser.close();
}
