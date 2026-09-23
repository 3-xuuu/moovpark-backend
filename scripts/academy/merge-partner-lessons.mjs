import { writeFileSync } from "node:fs";
import { join } from "node:path";
import source from "./content/partner.source24.mjs";
import { buildPartnerFriendlyCourse } from "./partner-friendly-course.mjs";
import { applyPartnerCurrentCorrections } from "./partner-current-corrections.mjs";

const OUT = join(import.meta.dirname, "content", "partner.mjs");
const course = applyPartnerCurrentCorrections(buildPartnerFriendlyCourse(source));

writeFileSync(OUT, `export default ${JSON.stringify(course, null, 2)};\n`, "utf8");

let count = 0;
for (const chapter of course.chapters) {
  for (const lesson of chapter.lessons) {
    count += 1;
    const words = (lesson.content.vi.match(/[\p{L}\p{N}]+/gu) ?? []).length;
    console.log(`${String(count).padStart(2)}. ${lesson.slug} | vi ${words}w | ${lesson.durationSec}s`);
  }
}
