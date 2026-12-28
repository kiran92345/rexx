import fs from "node:fs";
import path from "node:path";

const root = process.cwd();
const gradlePath = path.join(root, "app", "build.gradle.kts");
const outPath = path.join(root, "public", "version.json");

let versionName = "1.0.0";
let versionCode = 1;

if (fs.existsSync(gradlePath)) {
  const gradle = fs.readFileSync(gradlePath, "utf8");
  const nameMatch = gradle.match(/versionName\s*=\s*"([^"]+)"/);
  const codeMatch = gradle.match(/versionCode\s*=\s*(\d+)/);
  if (nameMatch) versionName = nameMatch[1].trim();
  if (codeMatch) versionCode = Number(codeMatch[1]);
}

const repo = "kiran92345/rexx";
const payload = {
  appName: "REXX",
  packageName: "com.rexx.agent",
  versionName,
  versionCode,
  minAndroid: "Android 8.0+ (API 26)",
  targetAndroid: "Android 16 (API 36)",
  languages: ["English", "Telugu", "Hindi", "Kannada", "Malayalam", "Tamil"],
  updatedAt: new Date().toISOString(),
  repo,
  releasesUrl: `https://github.com/${repo}/releases`,
  latestReleaseUrl: `https://github.com/${repo}/releases/latest`,
  latestReleaseApi: `https://api.github.com/repos/${repo}/releases/latest`,
  allReleasesApi: `https://api.github.com/repos/${repo}/releases?per_page=6`,
  flavors: [
    {
      id: "personal",
      label: "REXX Personal",
      assetName: "app-personal-debug.apk",
      fallbackUrl: `https://github.com/${repo}/releases/latest`,
      description: "Full voice assistant + 96dp floating circle + optional autonomous Accessibility agent."
    },
    {
      id: "play",
      label: "REXX Play Safe",
      assetName: "app-play-debug.apk",
      fallbackUrl: `https://github.com/${repo}/releases/latest`,
      description: "Play-compliant deterministic build with Intents & fixed scripts only."
    }
  ]
};

fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, JSON.stringify(payload, null, 2) + "\n", "utf8");
console.log(`Synced public/version.json -> v${versionName} (code ${versionCode})`);
