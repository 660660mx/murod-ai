// O'yin fayllarini ilova ichiga ko'chiradi va server manzilini yozadi
import { cpSync, rmSync, readFileSync, writeFileSync } from "node:fs";
const { server } = JSON.parse(readFileSync("sozlama.json", "utf8")); if (!/^https:\/\/[a-z0-9.-]+$/.test(server)) throw new Error("server manzili noto'g'ri: " + server);
rmSync("www", { recursive: true, force: true }); cpSync("../public", "www", { recursive: true }); cpSync("../shared", "www/shared", { recursive: true }); rmSync("www/.well-known", { recursive: true, force: true });
const h = readFileSync("www/index.html", "utf8"), a = '<script src="/shared/physics.js">'; if (!h.includes(a)) throw new Error("index.html o'zgargan");
writeFileSync("www/index.html", h.replace(a, `<script>window.STOL_SERVER=${JSON.stringify(server)}</script>\n  ${a}`)); console.log("www tayyor, server " + server);
