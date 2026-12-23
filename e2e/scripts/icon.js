// Draws the icons of the desktop program and of the site from
// desktop/packaging/icon.svg, each size anew, so that small ones stay sharp. Run from e2e/:
//   npm run icon
import { chromium } from "@playwright/test";
import { readFile, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const DESKTOP = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../../desktop");
const WINDOW = path.join(DESKTOP, "src/main/resources/com/socialpath/desktop");
const SITE = path.resolve(DESKTOP, "../src/main/resources/static/pictures");

const browser = await chromium.launch();
const page = await browser.newPage();
const svg = await readFile(path.join(DESKTOP, "packaging/icon.svg"), "utf8");

// Below this size the letters would blur: they are drawn larger and darker, without the shadow.
const SMALL = 24;
const SMALL_STYLE = `.message { transform: translate(50px, 47px) scale(1.24) translate(-50px, -46px) }
    .shadow { display: none } .line { stroke: #b83c04; stroke-width: 8.5 }`;

/** The icon as PNG bytes; margin is the empty edge, as a share of the size, style is added CSS. */
async function draw(size, margin = 0, style = "") {
    await page.setViewportSize({ width: size, height: size });
    await page.setContent(`<style>body { margin: 0 } svg { display: block; margin: ${size * margin}px;
        width: ${size * (1 - 2 * margin)}px } ${size <= SMALL ? SMALL_STYLE : ""} ${style}</style>${svg}`);
    return page.screenshot({ omitBackground: true });
}

/** An .ico: a table of the pictures, then the pictures. */
function ico(sizes, pictures) {
    const head = Buffer.alloc(6 + 16 * sizes.length);
    head.writeUInt16LE(1, 2);
    head.writeUInt16LE(sizes.length, 4);
    let offset = head.length;
    sizes.forEach((size, i) => {
        const at = 6 + 16 * i;
        head.writeUInt8(size % 256, at); // 256 is written as 0
        head.writeUInt8(size % 256, at + 1);
        head.writeUInt16LE(1, at + 4);
        head.writeUInt16LE(32, at + 6);
        head.writeUInt32LE(pictures[i].length, at + 8);
        head.writeUInt32LE(offset, at + 12);
        offset += pictures[i].length;
    });
    return Buffer.concat([head, ...pictures]);
}

/** An .icns: each picture after its type and length. */
function icns(types, pictures) {
    const block = (type, body) => {
        const head = Buffer.alloc(8);
        head.write(type, 0, "ascii");
        head.writeUInt32BE(body.length + 8, 4);
        return Buffer.concat([head, body]);
    };
    return block("icns", Buffer.concat(types.map((type, i) => block(type, pictures[i]))));
}

async function drawAll(sizes, margin) {
    const pictures = [];
    for (const size of sizes) {
        pictures.push(await draw(size, margin));
    }
    return pictures;
}

try {
    const windows = [16, 20, 24, 32, 40, 48, 64, 256];
    await writeFile(path.join(DESKTOP, "packaging/icon.ico"), ico(windows, await drawAll(windows)));

    // macOS icons have an empty edge around them.
    const mac = { ic11: 32, ic12: 64, ic07: 128, ic08: 256, ic09: 512, ic10: 1024 };
    await writeFile(path.join(DESKTOP, "packaging/icon.icns"),
        icns(Object.keys(mac), await drawAll(Object.values(mac), 0.1)));

    for (const size of [16, 32, 48, 256]) {
        await writeFile(path.join(WINDOW, `icon-${size}.png`), await draw(size));
    }
    for (const size of [16, 32, 48]) {
        await writeFile(path.join(SITE, `icon-${size}.png`), await draw(size));
    }
    // iPhones round the corners themselves.
    await writeFile(path.join(SITE, "icon-touch.png"), await draw(180, 0, "rect { rx: 0 }"));
    console.log("saved the icons in desktop/ and in the site's pictures");
} finally {
    await browser.close();
}
