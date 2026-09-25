// Sinh kịch bản quay cho course gộp CENTER + COMPLEX:
//   docs/ACADEMY_OPERATIONS_VIDEO_SCRIPT.md  — lời thoại, timeline và cảnh quay.
//   docs/ACADEMY_OPERATIONS_VOICEOVER.md     — chỉ phần chữ dùng cho giọng đọc AI.
import { writeFileSync } from "node:fs";
import { join } from "node:path";
import course from "./content/operations.mjs";

const DOCS_DIR = join(import.meta.dirname, "..", "..", "..", "docs");
const SCRIPT_PATH = join(DOCS_DIR, "ACADEMY_OPERATIONS_VIDEO_SCRIPT.md");
const VOICE_PATH = join(DOCS_DIR, "ACADEMY_OPERATIONS_VOICEOVER.md");
const WPM = 140;
const PAUSE_FACTOR = 1.15;

const POLICY_LABEL = {
    ROOT_COMMON: "CENTER Professional/Hyper License hoặc COMPLEX root",
    HYPER_ROOT: "CENTER Hyper License (SCALE-UP) hoặc COMPLEX root",
    WEBSITE_ROOT: "CENTER Professional có Website add-on, CENTER Hyper License hoặc COMPLEX root",
    COMPLEX_ROOT: "COMPLEX root",
};

const VIDEO_PREP = {
    "center-root-overview": "Một root tenant đã có logo, thông tin liên hệ, 2 chi nhánh và số liệu tổng quan trong tuần.",
    "branches-and-delegation": "Một chi nhánh demo mới, một tài khoản quản lý chi nhánh và danh sách capability có thể bật/tắt.",
    "people-records-and-import": "Hai giáo viên, vài học viên thuộc nhiều chi nhánh; một file Excel học viên đúng mẫu và một bản có lỗi.",
    "migration-center-and-moov-ai": "Tài khoản CENTER hoặc COMPLEX root; một file Excel/CSV demo có mapping đúng, dòng trùng và dòng lỗi; một migration job đã hoàn tất để quay Reconcile; Moov AI có tài liệu knowledge, chat thật, chat sandbox, dữ liệu usage và số dư credit demo. Không dùng dữ liệu production.",
    "staff-recruitment-and-training": "Nhân sự demo đủ các role, một tin tuyển dụng có ứng viên và một khoá đào tạo nội bộ ở trạng thái nháp.",
    "attendance-chainwide": "Ít nhất 2 lớp ở 2 chi nhánh có dữ liệu có mặt, vắng và đi trễ trong cùng khoảng ngày.",
    "moovpass-and-gate-scans": "Dùng CENTER Professional có Website add-on, CENTER Hyper hoặc COMPLEX; chuẩn bị một học viên còn lượt, một học viên hết lượt và lịch sử quét gồm cả thành công lẫn bị từ chối.",
    "bank-and-online-payments": "Một tài khoản ngân hàng root, một tài khoản của chi nhánh và cấu hình cổng thanh toán demo chưa chứa khoá thật.",
    "invoices-and-revenue": "Hoá đơn học phí và hoá đơn gói dịch vụ ở nhiều trạng thái; doanh thu phát sinh ở ít nhất 2 chi nhánh.",
    "payroll-and-plan": "Một kỳ lương nháp, đề xuất từ chi nhánh, lịch sử gói và số liệu hạn mức gần chạm trần.",
    "hyper-inbox-banner-and-ai": "Inbox có yêu cầu tư vấn chưa xử lý, một banner nháp và dữ liệu demo để mở Moov AI; nếu quay tab Đơn khách/Sự kiện thì dùng tenant có Website.",
    "targeted-notifications": "Danh sách phụ huynh, giáo viên và lớp demo; soạn sẵn tiêu đề/nội dung thông báo không chứa dữ liệu thật.",
    "reports-certificates-and-reviews": "Một mẫu báo cáo nháp, một mẫu chứng chỉ đã phát hành, học viên hoàn thành khoá và vài đánh giá demo.",
    "complex-tree-foundation": "Một COMPLEX có ít nhất 3 khu ở nhiều trạng thái, quota gần ngưỡng và pool nhân sự root đã có dữ liệu.",
    "zone-delegation-and-guardrails": "Hai khu có capability khác nhau, một tài khoản khu để đối chiếu trước/sau và thông báo nháp theo khu.",
    "public-tenant-content": "Tenant đã có Website entitlement, subdomain, logo và bộ màu demo; ưu tiên quay bằng CENTER Professional có Website add-on để minh hoạ Draft → Preview → Publish.",
    "flagship-complex-map": "Ít nhất 3 khu có địa chỉ/toạ độ demo và một khu thiếu dữ liệu để minh hoạ bước kiểm tra.",
    "complex-finance-control": "Tài khoản ngân hàng root/khu, doanh thu theo 3 khu, hai loại hoá đơn, một kỳ lương nháp và checklist rà soát tháng có người phụ trách/hạn xử lý.",
};

const MERGE_AUDIT = [
    ["Video 3 + 4", "Cùng ROOT_COMMON", "19 phút, 5 màn và 5 nhóm nghiệp vụ", "Không gộp"],
    ["Video 7 + 8", "Cùng ROOT_COMMON", "17 phút, gồm nhận tiền, cổng thanh toán, hoá đơn và doanh thu", "Không gộp"],
    ["Video 10 + 11", "Cùng ROOT_COMMON", "Video 10 có nhiều tab theo entitlement Website/AI; Video 11 là quy trình thông báo riêng", "Không gộp"],
    ["Video 16 + 17", "Cùng nhóm tenant công khai", "Khác COMPLEX_ROOT và WEBSITE_ROOT; gộp sẽ mở sai bản đồ Complex cho Center có Website", "Không gộp"],
];

const CUSTOM_TIMELINES = {
    "public-tenant-content": [
        {
            start: 0,
            end: 15,
            action: "Hiện tiêu đề “Thiết lập và xuất bản Tenant Page”, sau đó mở `/admin/tenant-page`.",
            voice: "Video này hướng dẫn toàn bộ luồng thiết lập Tenant Page, xem trước bản nháp và xuất bản trang công khai.",
            result: "Tiêu đề rõ, giao diện tiếng Việt và đúng tenant demo.",
        },
        {
            start: 15,
            end: 45,
            action: "Cuộn chậm từ đầu trang để giới thiệu các nhóm cấu hình; chỉ vào URL công khai của tenant.",
            voice: "Tenant Page là nơi CENTER có Website add-on, CENTER Hyper hoặc Complex dựng mặt tiền công khai. Trước khi chỉnh, hãy kiểm đúng tenant và đúng địa chỉ trang, vì mọi thay đổi được xuất bản sẽ ảnh hưởng trực tiếp đến khách truy cập.",
            result: "Tên tenant, trạng thái subdomain và các nhóm cấu hình hiện rõ.",
        },
        {
            start: 45,
            end: 90,
            action: "Tại `Giao diện trang`, mở bốn thẻ mẫu, chọn một mẫu khác và xác nhận cảnh báo nếu xuất hiện.",
            voice: "Bắt đầu bằng mẫu giao diện. Mỗi mẫu có màu, kiểu trình bày và nhóm section mặc định khác nhau. Hãy đọc phần mô tả và xem trước các section trước khi chọn. Đổi mẫu có thể làm một số section không được mẫu mới hỗ trợ tạm ẩn, nên chưa xuất bản ngay sau bước này.",
            result: "Mẫu mới được đánh dấu đang chọn và trang nạp lại đúng cấu hình mẫu.",
        },
        {
            start: 90,
            end: 135,
            action: "Mở nhóm màu sắc và kiểu chữ; đổi một màu thương hiệu và font demo, sau đó giữ phần preview nút trên màn hình.",
            voice: "Tiếp theo, chỉnh màu thương hiệu, màu nút, màu chữ và font. Chỉ dùng màu có độ tương phản dễ đọc. Phần xem trước nhỏ giúp kiểm nhanh nút chính và nút kêu gọi hành động, nhưng vẫn cần xem toàn trang ở bước Preview trước khi công khai.",
            result: "Màu và font demo thay đổi; chữ trên nút vẫn dễ đọc.",
        },
        {
            start: 135,
            end: 195,
            action: "Tại `Bố cục trang`, kéo một section bằng tay cầm, dùng nút lên/xuống cho section khác rồi tắt một section demo.",
            voice: "Ở Bố cục trang, bạn có thể sắp xếp thứ tự và bật hoặc tắt từng section. Kéo bằng tay cầm khi dùng chuột; trên thiết bị cảm ứng có thể dùng nút lên xuống. Chỉ bật phần đã có nội dung. Một section trống dù được bật vẫn tạo trải nghiệm thiếu hoàn thiện cho khách.",
            result: "Thứ tự section đổi, section demo được tắt và trạng thái tự động lưu xuất hiện.",
        },
        {
            start: 195,
            end: 255,
            action: "Mở `Nội dung landing page`; mở nhóm Hero, sửa tiêu đề, mô tả và CTA demo rồi chờ autosave hoàn tất.",
            voice: "Mở phần Nội dung landing page và chỉnh nhóm Hero trước. Tiêu đề nên nói rõ giá trị chính, mô tả ngắn gọn, còn CTA phải dẫn đến hành động cụ thể như xem lớp hoặc đăng ký tư vấn. Các trường được sửa sẽ tự lưu vào bản nháp; chưa có nội dung nào lên trang thật ở thời điểm này.",
            result: "Hero và CTA có nội dung demo mới; chỉ báo autosave kết thúc.",
        },
        {
            start: 255,
            end: 300,
            action: "Mở `Menu header`; đổi nhãn một mục, chọn đúng loại đích đến và sắp xếp lại vị trí mục đó.",
            voice: "Menu header cần ngắn và dẫn đúng nơi. Chọn đúng loại đích đến: section trên trang, trang con hoặc đường dẫn phù hợp. Sau khi đổi nhãn hoặc vị trí, kiểm để không tạo hai mục cùng nghĩa và không để liên kết dẫn tới phần đang bị tắt.",
            result: "Mục menu có nhãn, loại đích và vị trí mới; thay đổi được tự lưu vào draft.",
        },
        {
            start: 300,
            end: 345,
            action: "Tại `Các trang con`, bật/tắt một trang demo và đối chiếu với mục menu vừa chỉnh.",
            voice: "Các trang con như FAQ có cấu hình hiển thị riêng. Nếu tắt một trang, hãy kiểm lại menu để không còn liên kết chết. Nếu bật trang, hãy chắc rằng nội dung đã sẵn sàng và thống nhất với thông tin trên trang chủ.",
            result: "Trạng thái trang con khớp với menu điều hướng.",
        },
        {
            start: 345,
            end: 385,
            action: "Cuộn lên thanh trạng thái màu vàng; chỉ lần lượt `Huỷ thay đổi`, `Xem trước` và `Xuất bản` nhưng chưa bấm xuất bản.",
            voice: "Khi hệ thống hiện thanh thay đổi chưa xuất bản, toàn bộ chỉnh sửa bố cục, nội dung, menu và trang con đang nằm chung trong một Draft. Nút Huỷ sẽ bỏ toàn bộ draft, còn Xuất bản cũng đưa toàn bộ thay đổi lên live cùng lúc; không thể xuất bản riêng từng phần.",
            result: "Thanh draft chung và đủ ba hành động được nhìn thấy rõ.",
        },
        {
            start: 385,
            end: 455,
            action: "Bấm `Xem trước`; lần lượt chọn Desktop, Tablet và Mobile, cuộn qua Hero, menu và section vừa sửa.",
            voice: "Bấm Xem trước để đọc bản nháp như một khách truy cập. Kiểm lần lượt Desktop, Tablet và Mobile. Quan sát Hero có bị xuống dòng xấu không, menu có vừa màn hình không, CTA có dễ bấm không, thứ tự section có hợp lý không và section vừa tắt đã biến mất chưa.",
            result: "Preview mở đúng draft; ba kích thước thiết bị hiển thị lần lượt và không có lỗi bố cục rõ ràng.",
        },
        {
            start: 455,
            end: 510,
            action: "Đóng Preview, cuộn lại các khu vực vừa thay đổi và đối chiếu checklist trước khi publish.",
            voice: "Đóng Preview và rà lại lần cuối. Kiểm tên thương hiệu, màu, Hero, CTA, menu, trang con, thứ tự section, số liên hệ và đường dẫn đăng ký. Vì Publish áp dụng toàn bộ draft, đừng chỉ kiểm phần vừa sửa sau cùng rồi bỏ sót thay đổi được lưu từ trước.",
            result: "Checklist được đối chiếu đủ; không còn thay đổi ngoài ý muốn.",
        },
        {
            start: 510,
            end: 555,
            action: "Bấm `Xuất bản`, chờ thông báo thành công và giữ thanh trạng thái cho đến khi draft biến mất.",
            voice: "Khi mọi thứ đã đúng, bấm Xuất bản và chờ thông báo thành công. Không đóng trang trong lúc hệ thống đang xử lý. Thanh draft biến mất cho biết bản nháp đã được đưa lên trang thật; nếu còn thanh này, hãy kiểm lỗi trước khi thử lại.",
            result: "Thông báo publish thành công xuất hiện và thanh draft biến mất.",
        },
        {
            start: 555,
            end: 585,
            action: "Mở URL công khai ở tab mới, tải lại trang và kiểm nhanh Hero, menu, CTA cùng section vừa chỉnh.",
            voice: "Cuối cùng, mở URL công khai ở tab mới và tải lại trang. Xác nhận Hero, menu, CTA và bố cục đang hiển thị đúng như Preview. Đây mới là bước kết thúc; thông báo thành công trong trang quản trị chưa thay thế việc kiểm tra trải nghiệm thật.",
            result: "Trang public hiển thị đúng phiên bản vừa xuất bản.",
        },
        {
            start: 585,
            end: 600,
            action: "Giữ trang public và hiện checklist: Chọn mẫu → Chỉnh nội dung → Preview → Publish → Kiểm trang thật.",
            voice: "Tóm lại: chọn mẫu, chỉnh nội dung, kiểm toàn bộ Draft trên ba thiết bị, xuất bản rồi mở trang thật để xác nhận.",
            result: "Kết thúc video với trang public và checklist đầy đủ.",
        },
    ],
};

function words(text) {
    return (String(text).match(/[\p{L}\p{N}]+/gu) ?? []).length;
}

function clock(seconds) {
    const value = Math.max(0, Math.round(seconds));
    return `${Math.floor(value / 60)}:${String(value % 60).padStart(2, "0")}`;
}

function splitH3(markdown) {
    const body = String(markdown).replace(/^##\s+.+\r?\n+/, "").trim();
    return body.split(/\r?\n(?=### )/).map((part) => {
        const nl = part.indexOf("\n");
        return {
            title: part.slice(0, nl < 0 ? part.length : nl).replace(/^###\s+/, "").trim(),
            body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
        };
    });
}

function splitH4(body) {
    const parts = String(body).split(/\r?\n(?=#### )/);
    const lead = parts.shift()?.trim() ?? "";
    const sections = parts.map((part) => {
        const nl = part.indexOf("\n");
        return {
            title: part.slice(0, nl < 0 ? part.length : nl).replace(/^####\s+/, "").trim(),
            body: (nl < 0 ? "" : part.slice(nl + 1)).trim(),
        };
    });
    return { lead, sections };
}

function plainSpeech(text) {
    return String(text)
        .replace(/^#{1,6}\s+/gm, "")
        .replace(/^[-*]\s+/gm, "")
        .replace(/\*\*/g, "")
        .replace(/`/g, "")
        .replace(/academy\.moovpark\.com/gi, "trang Academy công khai")
        .replace(/\[([^\]]+)]\([^)]+\)/g, "$1")
        .replace(/[ \t]{2,}/g, " ")
        .replace(/[ \t]*\n[ \t]*/g, "\n")
        .replace(/\n{3,}/g, "\n\n")
        .trim();
}

function narration(section) {
    const parsed = splitH4(section.body);
    const spokenSections = parsed.sections.filter((item) => item.title !== "Quy trình thao tác");
    return plainSpeech([
        parsed.lead,
        ...spokenSections.map((item) => item.body),
    ].filter(Boolean).join("\n\n"));
}

function actions(section) {
    const process = splitH4(section.body).sections.find((item) => item.title === "Quy trình thao tác");
    if (!process) return [];
    return process.body
        .split(/\r?\n/)
        .map((line) => line.trim())
        .filter((line) => line.startsWith("- "))
        .map((line) => line.slice(2).trim());
}

function accountFor(lesson, screens) {
    if (lesson.accessPolicy === "ROOT_COMMON" && screens.some((screen) => screen.split("?")[0] === "/admin/subscription")) {
        return "CENTER gói Professional — tài khoản Hyper License không hiện menu Gói cước.";
    }
    return POLICY_LABEL[lesson.accessPolicy] ?? lesson.accessPolicy;
}

function splitNarration(text, count) {
    const units = String(text)
        .replace(/\s*\n+\s*/g, " ")
        .match(/[^.!?]+(?:[.!?]+["”']*|$)/gu)
        ?.map((item) => item.trim())
        .filter(Boolean) ?? [];
    if (!units.length) return Array.from({ length: count }, () => "");

    const chunks = [];
    let current = [];
    let currentWords = 0;
    let remainingWords = units.reduce((sum, unit) => sum + words(unit), 0);
    for (const unit of units) {
        const slotsLeft = count - chunks.length;
        const target = Math.max(1, Math.ceil(remainingWords / slotsLeft));
        if (current.length && currentWords >= target && chunks.length < count - 1) {
            chunks.push(current.join(" "));
            remainingWords -= currentWords;
            current = [];
            currentWords = 0;
        }
        current.push(unit);
        currentWords += words(unit);
    }
    if (current.length) chunks.push(current.join(" "));
    while (chunks.length < count) chunks.push("");
    return chunks;
}

function resultFor(action, screen, isLast) {
    const value = action.toLocaleLowerCase("vi");
    if (/không |đừng |tránh /.test(value)) return "Dữ liệu được giữ nguyên và giới hạn thao tác được minh hoạ rõ.";
    if (/lưu|tạo|gửi|cấp|duyệt|xác nhận|đăng|tải lên|đổi mật khẩu/.test(value)) {
        return isLast
            ? "Thông báo thành công và kết quả cuối hiển thị rõ."
            : "Dữ liệu demo được tạo hoặc cập nhật thành công.";
    }
    if (/xuất excel|xuất pdf|tải file|tải mẫu/.test(value)) return "File demo được tải hoặc mở xem trước thành công.";
    if (/chọn|lọc|tìm/.test(value)) return "Danh sách hoặc chi tiết đúng phạm vi đã chọn được hiển thị.";
    if (/kiểm|đọc|nhìn|rà|đối chiếu|xem/.test(value)) return "Thông tin cần đối chiếu hiện rõ trong khung hình.";
    if (/mở|vào|chuyển/.test(value)) return `Đúng khu vực cần quay trên \`${screen}\` được hiển thị.`;
    return isLast ? "Giữ kết quả cuối 2–3 giây để người xem đọc." : "Thao tác hoàn tất trên dữ liệu demo.";
}

function tableCell(text) {
    return String(text).replace(/\s*\n+\s*/g, " ").replace(/\|/g, "\\|").trim();
}

function screenForAction(block, action, lesson) {
    if (/lịch sử quét/i.test(action) && block.screen.startsWith("/admin/moovpass")) {
        return "/admin/moovpass?tab=history";
    }
    if (lesson.slug === "hyper-inbox-banner-and-ai") {
        return /moov ai|lịch sử chat|câu hỏi gợi ý/i.test(action)
            ? "/admin/ai-assistant"
            : block.screen;
    }
    return block.screen;
}

function buildTimeline(blocks, targetSec, lesson) {
    const contentRows = [];
    for (const block of blocks) {
        const rowCount = Math.max(block.actions.length, Math.ceil(words(block.narration) / 65), 1);
        const speechChunks = splitNarration(block.narration, rowCount);
        for (let index = 0; index < rowCount; index += 1) {
            const sourceAction = block.actions[index]
                ?? `Giữ màn hình và chỉ vùng dữ liệu liên quan đến “${block.title}”.`;
            const screen = screenForAction(block, sourceAction, lesson);
            const action = index === 0 || screen !== block.screen
                ? `Mở \`${screen}\`. ${sourceAction}`
                : sourceAction;
            const voice = speechChunks[index]
                || `Tiếp theo, ${sourceAction.charAt(0).toLocaleLowerCase("vi")}${sourceAction.slice(1)}`;
            contentRows.push({
                action,
                voice,
                result: resultFor(sourceAction, screen, index === rowCount - 1),
                weight: Math.max(15, Math.ceil((words(voice) / WPM) * 60 * PAUSE_FACTOR)),
            });
        }
    }

    const introSec = 15;
    const outroSec = 15;
    const contentBudget = targetSec - introSec - outroSec;
    const minimumTotal = contentRows.length * 12;
    const flexibleBudget = Math.max(0, contentBudget - minimumTotal);
    const totalWeight = contentRows.reduce((sum, row) => sum + row.weight, 0);
    const durations = contentRows.map((row) => 12 + Math.floor((flexibleBudget * row.weight) / totalWeight));
    const allocated = durations.reduce((sum, value) => sum + value, 0);
    if (durations.length) durations[durations.length - 1] += contentBudget - allocated;

    const rows = [{
        start: 0,
        end: introSec,
        action: `Hiện tiêu đề “${lesson.title.vi}”, sau đó mở màn đầu tiên.`,
        voice: `Video này hướng dẫn ${lesson.title.vi.toLocaleLowerCase("vi")}.`,
        result: "Tiêu đề rõ, giao diện tiếng Việt và đúng tenant demo.",
    }];
    let cursor = introSec;
    contentRows.forEach((row, index) => {
        const end = cursor + durations[index];
        rows.push({ ...row, start: cursor, end });
        cursor = end;
    });
    rows.push({
        start: cursor,
        end: targetSec,
        action: "Giữ màn kết quả cuối và hiện checklist ngắn của video.",
        voice: "Tóm lại, hãy thao tác đúng phạm vi tài khoản và luôn kiểm kết quả trước khi chuyển bước.",
        result: "Kết thúc video; kết quả cuối còn trên màn hình.",
    });
    return rows;
}

function buildVideo(chapter, lesson, index) {
    const sections = splitH3(lesson.content.vi);
    if (!Array.isArray(lesson.videoSections) || lesson.videoSections.length !== sections.length) {
        throw new Error(`${lesson.slug}: videoSections không khớp ${sections.length} mục nội dung`);
    }

    const blocks = sections.map((section, sectionIndex) => ({
        ...section,
        narration: narration(section),
        actions: actions(section),
        screen: lesson.videoSections[sectionIndex].practicePath ?? lesson.practicePath,
    }));
    const customTimeline = CUSTOM_TIMELINES[lesson.slug];
    const narrationWords = customTimeline
        ? customTimeline.reduce((sum, row) => sum + words(row.voice), 0)
        : blocks.reduce((sum, block) => sum + words(block.narration) + words(block.title), 0);
    const narrationSec = Math.ceil((narrationWords / WPM) * 60 * PAUSE_FACTOR);
    const targetSec = customTimeline?.at(-1)?.end ?? Math.max(lesson.durationSec, narrationSec);
    const inferredScreens = [
        ...blocks.map((block) => block.screen),
        ...(lesson.extraVideoScreens ?? []),
    ];
    const screens = [...new Set((lesson.recordingScreens?.length
        ? lesson.recordingScreens
        : inferredScreens).filter(Boolean))];
    return {
        index: index + 1,
        chapter,
        lesson,
        blocks,
        screens,
        narrationWords,
        targetSec,
        timeline: customTimeline ?? buildTimeline(blocks, targetSec, lesson),
        file: `operations-${String(index + 1).padStart(2, "0")}-${lesson.slug}.mp4`,
    };
}

const videos = [];
for (const chapter of course.chapters) {
    for (const lesson of chapter.lessons) videos.push(buildVideo(chapter, lesson, videos.length));
}

for (const video of videos) {
    if (!VIDEO_PREP[video.lesson.slug]) throw new Error(`${video.lesson.slug}: thiếu dữ liệu chuẩn bị quay`);
    if (video.timeline[0].start !== 0 || video.timeline.at(-1).end !== video.targetSec) {
        throw new Error(`${video.lesson.slug}: timeline không phủ đủ thời lượng`);
    }
    video.timeline.forEach((row, index) => {
        if (row.end <= row.start || (index > 0 && row.start !== video.timeline[index - 1].end)) {
            throw new Error(`${video.lesson.slug}: timeline lỗi tại hàng ${index + 1}`);
        }
    });
}

const topicCount = videos.reduce((sum, video) => sum + video.blocks.length, 0);
const totalDuration = videos.reduce((sum, video) => sum + video.targetSec, 0);

const script = [
    "# Kịch bản quay video Academy — OPERATIONS",
    "",
    `Course: **${course.title.vi}** · **${videos.length} video** · một video cho mỗi lesson nội dung.`,
    "",
    "Quiz không quay video. Course Partner chi nhánh giữ kịch bản riêng và không nằm trong tài liệu này.",
    "",
    "## Chuẩn bị trước khi quay",
    "",
    "- Dùng tenant demo với dữ liệu giả nhưng nhìn như thật; không quay dữ liệu production.",
    "- Cần ba trạng thái tài khoản: CENTER Professional, CENTER Hyper License (SCALE-UP) và COMPLEX root.",
    "- Đọc đúng cột Tài khoản quay. Lesson khóa theo role/plan nên mở sai tài khoản sẽ không có menu hoặc không xem được bài.",
    "- Mở sẵn các màn hình ghi trong từng video ở các tab liền nhau. Tắt thông báo trình duyệt và che dữ liệu cá nhân.",
    "- Kịch bản dùng cùng format ACADEMIC: đọc cột Lời thoại và thực hiện cột Thao tác trên màn hình theo từng hàng.",
    "- Mỗi lần lưu/gửi/tạo, giữ kết quả 2–3 giây. Không dừng con trỏ trước nút hành động.",
    "",
    `## Tổng quan ${videos.length} video`,
    "",
    "| # | Video | Policy | Tài khoản quay | File | Ước lượng |",
    "|---:|---|---|---|---|---:|",
    ...videos.map((video) => `| ${video.index} | ${video.lesson.title.vi} | \`${video.lesson.accessPolicy}\` | ${accountFor(video.lesson, video.screens)} | \`${video.file}\` | ${clock(video.targetSec)} |`),
    "",
    `Tổng thời lượng mục tiêu: **${clock(totalDuration)}**.`,
    "",
    "## Đánh giá có nên gộp thêm lesson không",
    "",
    `**Khuyến nghị: giữ ${videos.length} lesson/video.** ACADEMIC là một role với 7 video; Operations bao phủ CENTER + COMPLEX, ba tầng quyền và ${topicCount} chủ đề thao tác. Thời lượng trung bình hiện là ${clock(Math.round(totalDuration / videos.length))}/video. Những video ngắn không thể gộp an toàn với bài kế bên vì khác access policy.`,
    "",
    "| Ứng viên gộp | Điểm thuận | Vấn đề | Kết luận |",
    "|---|---|---|---|",
    ...MERGE_AUDIT.map((row) => `| ${row.map(tableCell).join(" | ")} |`),
    "",
];

for (const video of videos) {
    script.push(
        "---",
        "",
        `## Video ${video.index} — ${video.lesson.title.vi}`,
        "",
        `- **File**: \`${video.file}\``,
        `- **Lesson slug**: \`${video.lesson.slug}\``,
        `- **Chương**: ${video.chapter.title.vi}`,
        `- **Access policy**: \`${video.lesson.accessPolicy}\``,
        `- **Tài khoản quay**: ${accountFor(video.lesson, video.screens)}`,
        `- **Màn cần mở**: ${video.screens.map((screen) => `\`${screen}\``).join(", ")}`,
        `- **Ước lượng**: ${clock(video.targetSec)} — ${video.narrationWords} từ`,
        `- **Chuẩn bị**: ${VIDEO_PREP[video.lesson.slug]}`,
        "",
        "### Timeline chi tiết",
        "",
        "| Mốc | Thao tác trên màn hình | Lời thoại | Kết quả cần thấy |",
        "|---|---|---|---|",
        ...video.timeline.map((row) => `| ${clock(row.start)}–${clock(row.end)} | ${tableCell(row.action)} | “${tableCell(row.voice)}” | ${tableCell(row.result)} |`),
        "",
    );
}

const voice = [
    "# Lời thoại OPERATIONS — bản cho giọng đọc AI",
    "",
    "Mỗi mục dưới đây là một video. Chỉ sao chép phần nội dung bên dưới tiêu đề cảnh vào công cụ giọng đọc.",
    "",
];
for (const video of videos) {
    voice.push("---", "", `## Video ${video.index} — ${video.lesson.title.vi}`, "", `File dựng: ${video.file}`, "");
    for (const row of video.timeline) voice.push(row.voice, "");
}

writeFileSync(SCRIPT_PATH, `${script.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");
writeFileSync(VOICE_PATH, `${voice.join("\n").replace(/\n{3,}/g, "\n\n").trim()}\n`, "utf8");

console.log(`wrote ${SCRIPT_PATH}`);
console.log(`wrote ${VOICE_PATH}`);
for (const video of videos) {
    console.log(`${String(video.index).padStart(2)}. ${clock(video.targetSec)} ${String(video.narrationWords).padStart(4)}w ${video.lesson.accessPolicy} ${video.file}`);
}
