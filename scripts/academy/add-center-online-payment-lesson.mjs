import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const centerFile = path.join(__dirname, "content", "center.mjs");
const { default: course } = await import(`${pathToFileURL(centerFile).href}?t=${Date.now()}`);

const finance = course.chapters.find((chapter) => chapter.title?.vi === "Tài chính và gói cước");
if (!finance) throw new Error("Missing CENTER finance chapter");

const peopleLesson = course.chapters
  .flatMap((chapter) => chapter.lessons)
  .find((item) => item.slug === "teachers-and-students-belong-to-chain");
if (peopleLesson) {
  peopleLesson.practiceLabel.vi = "Mở Giáo viên và Học viên";
  peopleLesson.practiceLabel.en = "Open Teachers and Students screens";
  peopleLesson.practiceLabel.zh = "打开教师和学员页面";
  peopleLesson.practiceLabel.th = "เปิดหน้าครูและนักเรียน";
  peopleLesson.practiceLabel.id = "Buka layar Guru dan Siswa";
  peopleLesson.practiceLabel.ms = "Buka skrin Guru dan Pelajar";
}

const bannerAiLesson = course.chapters
  .flatMap((chapter) => chapter.lessons)
  .find((item) => item.slug === "banner-and-moov-ai");
if (bannerAiLesson) {
  bannerAiLesson.practiceLabel.vi = "Mở Banner và Moov AI";
  bannerAiLesson.practiceLabel.en = "Open Banners and Moov AI";
  bannerAiLesson.practiceLabel.zh = "打开 Banner 和 Moov AI";
  bannerAiLesson.practiceLabel.th = "เปิด Banner และ Moov AI";
  bannerAiLesson.practiceLabel.id = "Buka Banner dan Moov AI";
  bannerAiLesson.practiceLabel.ms = "Buka Banner dan Moov AI";
}

const lessonSlug = "online-payment-vs-bank-account";
const lesson = {
  slug: lessonSlug,
  title: {
    vi: "Thanh toán online khác gì tài khoản ngân hàng",
    en: "Online payment versus bank account",
    zh: "在线支付与银行账户的区别",
    th: "การชำระเงินออนไลน์ต่างจากบัญชีธนาคารอย่างไร",
    id: "Perbedaan pembayaran online dan rekening bank",
    ms: "Perbezaan bayaran online dan akaun bank",
  },
  content: {
    vi: `## Thanh toán online khác gì tài khoản ngân hàng

Trong MoovPark, Tài khoản ngân hàng và Thanh toán online đều liên quan đến tiền, nhưng không làm cùng một việc. Tài khoản ngân hàng là thông tin nơi trung tâm nhận tiền: tên ngân hàng, số tài khoản, tên chủ tài khoản. Phụ huynh có thể nhìn thông tin này để chuyển khoản thủ công hoặc để nhân viên đối chiếu.

Thanh toán online là phần kết nối cổng thanh toán tự động. Khi bật đúng, phụ huynh thanh toán qua đường dẫn hoặc mã thanh toán, hệ thống nhận kết quả trả về và cập nhật trạng thái nhanh hơn. Nói đơn giản: tài khoản ngân hàng trả lời câu hỏi "tiền về đâu", còn thanh toán online trả lời câu hỏi "hệ thống có tự biết phụ huynh đã trả tiền chưa".

### Khi nào dùng bài này

Dùng khi trung tâm muốn giảm việc kiểm chuyển khoản thủ công, muốn phụ huynh thanh toán nhanh hơn, hoặc khi kế toán cần hiểu vì sao một giao dịch online khác với một giao dịch chuyển khoản thường.

### Quy trình thao tác

- Mở Thanh toán online.
- Kiểm trạng thái đã kết nối hay chưa.
- Nếu chưa kết nối, chuẩn bị thông tin nhà cung cấp thanh toán theo hướng dẫn của trung tâm.
- Nếu đã kết nối, kiểm tên nhà cung cấp, mã định danh và đường dẫn nhận thông báo thanh toán.
- Không bấm ngắt kết nối hoặc lưu cấu hình mới trên dữ liệu thật khi chưa được phép.

### Lỗi cần tránh

Đừng nhầm Thanh toán online với Tài khoản ngân hàng. Có tài khoản ngân hàng chưa có nghĩa là hệ thống tự xác nhận tiền. Muốn tự động xác nhận, trung tâm phải cấu hình kết nối thanh toán đúng và kiểm thử trước khi cho phụ huynh dùng rộng rãi.`,
    en: `## Online payment versus bank account

In MoovPark, Bank Accounts and Online Payment both relate to money, but they do not do the same job. A bank account is the place where the center receives money: bank name, account number, and account holder. Parents can use it for manual transfers, and staff can use it for reconciliation.

Online Payment is the automatic payment connection. When configured correctly, a parent can pay through a payment link or payment code, and the system can receive the result and update the payment status faster. In simple words: bank account answers "where does the money go", while online payment answers "can the system know the parent has paid".

### When to use this lesson

Use this when the center wants to reduce manual transfer checking, make parent payment easier, or help accounting understand the difference between an online payment and a normal transfer.

### Operating flow

- Open Online Payment.
- Check whether it is connected.
- If it is not connected, prepare the provider information required by the center.
- If it is connected, check the provider name, client identifier, and payment notification URL.
- Do not disconnect or save a new configuration on real data unless you are allowed.

### Mistake to avoid

Do not confuse Online Payment with Bank Accounts. Having a bank account does not mean the system can automatically confirm money. For automatic confirmation, the center must configure the payment connection and test it before parents use it broadly.`,
    zh: `## 在线支付与银行账户的区别

在 MoovPark 里，银行账户和在线支付都和收款有关，但作用不同。银行账户是中心收钱的地方，包括银行名称、账号和户名。家长可以按这些信息手动转账，员工也可以用它来对账。

在线支付是自动收款连接。配置正确后，家长可以通过支付链接或支付码付款，系统收到结果后能更快更新支付状态。简单说，银行账户回答“钱到哪里”，在线支付回答“系统能不能自动知道家长已经付款”。

### 什么时候使用本课

当中心想减少人工查转账、让家长付款更方便，或会计需要区分在线支付和普通转账时使用。

### 操作流程

- 打开在线支付。
- 检查是否已经连接。
- 如果尚未连接，先准备中心要求的支付服务商资料。
- 如果已经连接，检查服务商名称、客户识别信息和支付通知地址。
- 未经允许，不要在真实数据上断开连接或保存新配置。

### 避免的错误

不要把在线支付和银行账户混为一谈。有银行账户不代表系统会自动确认收款。要自动确认，中心必须正确配置支付连接，并先测试，再让家长大范围使用。`,
    th: `## การชำระเงินออนไลน์ต่างจากบัญชีธนาคารอย่างไร

ใน MoovPark บัญชีธนาคารและการชำระเงินออนไลน์เกี่ยวข้องกับเงินเหมือนกัน แต่ทำหน้าที่คนละอย่าง บัญชีธนาคารคือข้อมูลปลายทางรับเงินของศูนย์ เช่น ชื่อธนาคาร เลขบัญชี และชื่อเจ้าของบัญชี ผู้ปกครองใช้โอนเงินเองได้ และพนักงานใช้ตรวจสอบยอดได้

การชำระเงินออนไลน์คือการเชื่อมต่อช่องทางรับเงินอัตโนมัติ เมื่อเชื่อมต่อถูกต้อง ผู้ปกครองชำระผ่านลิงก์หรือรหัสชำระเงิน และระบบรับผลกลับมาเพื่ออัปเดตสถานะได้เร็วขึ้น พูดง่าย ๆ บัญชีธนาคารตอบว่า "เงินเข้าไหน" ส่วนการชำระเงินออนไลน์ตอบว่า "ระบบรู้เองไหมว่าจ่ายแล้ว"

### ใช้บทนี้เมื่อไร

ใช้เมื่อศูนย์ต้องการลดการตรวจสลิปด้วยมือ ทำให้ผู้ปกครองจ่ายง่ายขึ้น หรือให้ฝ่ายบัญชีเข้าใจความต่างระหว่างการจ่ายออนไลน์กับการโอนปกติ

### ขั้นตอนทำงาน

- เปิดการชำระเงินออนไลน์
- ตรวจว่ายังไม่เชื่อมหรือเชื่อมแล้ว
- หากยังไม่เชื่อม ให้เตรียมข้อมูลผู้ให้บริการตามที่ศูนย์กำหนด
- หากเชื่อมแล้ว ให้ตรวจชื่อผู้ให้บริการ รหัสลูกค้า และลิงก์รับแจ้งผลชำระเงิน
- อย่าตัดการเชื่อมหรือบันทึกค่าใหม่บนข้อมูลจริงถ้ายังไม่ได้รับอนุญาต

### ข้อผิดพลาดที่ควรเลี่ยง

อย่าสับสนการชำระเงินออนไลน์กับบัญชีธนาคาร การมีบัญชีธนาคารไม่ได้แปลว่าระบบยืนยันเงินให้อัตโนมัติ หากต้องการยืนยันอัตโนมัติ ศูนย์ต้องตั้งค่าการเชื่อมต่อและทดสอบก่อนให้ผู้ปกครองใช้งานจริง`,
    id: `## Perbedaan pembayaran online dan rekening bank

Di MoovPark, Rekening Bank dan Pembayaran Online sama-sama berhubungan dengan uang, tetapi tugasnya berbeda. Rekening bank adalah tempat pusat menerima uang: nama bank, nomor rekening, dan nama pemilik rekening. Orang tua bisa memakainya untuk transfer manual, dan staf bisa memakainya untuk mencocokkan pembayaran.

Pembayaran Online adalah koneksi pembayaran otomatis. Jika dikonfigurasi dengan benar, orang tua bisa membayar melalui tautan atau kode pembayaran, lalu sistem menerima hasilnya dan memperbarui status lebih cepat. Singkatnya: rekening bank menjawab "uang masuk ke mana", sedangkan pembayaran online menjawab "apakah sistem bisa tahu orang tua sudah membayar".

### Kapan memakai pelajaran ini

Gunakan saat pusat ingin mengurangi pemeriksaan transfer manual, membuat pembayaran orang tua lebih mudah, atau membantu akuntansi memahami perbedaan pembayaran online dan transfer biasa.

### Alur kerja

- Buka Pembayaran Online.
- Periksa apakah sudah terhubung.
- Jika belum terhubung, siapkan informasi penyedia pembayaran sesuai arahan pusat.
- Jika sudah terhubung, periksa nama penyedia, identitas klien, dan alamat pemberitahuan pembayaran.
- Jangan memutus koneksi atau menyimpan konfigurasi baru pada data asli tanpa izin.

### Kesalahan yang perlu dihindari

Jangan samakan Pembayaran Online dengan Rekening Bank. Memiliki rekening bank belum berarti sistem bisa mengonfirmasi uang secara otomatis. Untuk konfirmasi otomatis, pusat harus mengatur koneksi pembayaran dengan benar dan mengujinya sebelum dipakai luas oleh orang tua.`,
    ms: `## Perbezaan bayaran online dan akaun bank

Dalam MoovPark, Akaun Bank dan Bayaran Online sama-sama berkaitan dengan wang, tetapi tugasnya berbeza. Akaun bank ialah tempat pusat menerima wang: nama bank, nombor akaun dan nama pemilik akaun. Ibu bapa boleh menggunakannya untuk pindahan manual, dan staf boleh menggunakannya untuk semakan bayaran.

Bayaran Online ialah sambungan pembayaran automatik. Apabila dikonfigurasi dengan betul, ibu bapa boleh membayar melalui pautan atau kod bayaran, kemudian sistem menerima keputusan dan mengemas kini status dengan lebih cepat. Ringkasnya: akaun bank menjawab "wang masuk ke mana", manakala bayaran online menjawab "adakah sistem boleh tahu ibu bapa sudah membayar".

### Bila menggunakan pelajaran ini

Gunakan apabila pusat mahu mengurangkan semakan pindahan manual, memudahkan bayaran ibu bapa, atau membantu perakaunan memahami perbezaan bayaran online dan pindahan biasa.

### Aliran kerja

- Buka Bayaran Online.
- Semak sama ada ia sudah bersambung.
- Jika belum bersambung, sediakan maklumat penyedia bayaran mengikut arahan pusat.
- Jika sudah bersambung, semak nama penyedia, pengenalan klien dan alamat pemberitahuan bayaran.
- Jangan putuskan sambungan atau simpan konfigurasi baharu pada data sebenar tanpa kebenaran.

### Kesilapan yang perlu dielakkan

Jangan samakan Bayaran Online dengan Akaun Bank. Mempunyai akaun bank tidak bermaksud sistem boleh mengesahkan wang secara automatik. Untuk pengesahan automatik, pusat mesti menetapkan sambungan bayaran dengan betul dan mengujinya sebelum digunakan secara meluas oleh ibu bapa.`,
  },
  practicePath: "/admin/payment-provider",
  practiceLabel: {
    vi: "Mở màn Thanh toán online",
    en: "Open Online Payment screen",
    zh: "打开在线支付页面",
    th: "เปิดหน้าชำระเงินออนไลน์",
    id: "Buka layar Pembayaran Online",
    ms: "Buka skrin Bayaran Online",
  },
  durationSec: 300,
};

if (!finance.lessons.some((item) => item.slug === lessonSlug)) {
  const bankIndex = finance.lessons.findIndex((item) => item.slug === "chain-bank-accounts");
  finance.lessons.splice(bankIndex + 1, 0, lesson);
}

const questionText = "Tài khoản ngân hàng khác Thanh toán online ở điểm chính nào?";
if (!finance.quiz.questions.some((item) => item.question?.vi === questionText)) {
  finance.quiz.questions.splice(1, 0, {
    question: {
      vi: questionText,
      en: "What is the main difference between a bank account and Online Payment?",
      zh: "银行账户和在线支付的主要区别是什么？",
      th: "ความแตกต่างหลักระหว่างบัญชีธนาคารกับการชำระเงินออนไลน์คืออะไร?",
      id: "Apa perbedaan utama antara rekening bank dan Pembayaran Online?",
      ms: "Apakah perbezaan utama antara akaun bank dan Bayaran Online?",
    },
    options: [
      {
        key: "A",
        text: {
          vi: "Tài khoản ngân hàng là nơi nhận tiền; Thanh toán online giúp hệ thống nhận kết quả thanh toán tự động",
          en: "A bank account receives money; Online Payment helps the system receive payment results automatically",
          zh: "银行账户用于收钱；在线支付帮助系统自动接收付款结果",
          th: "บัญชีธนาคารคือที่รับเงิน ส่วนการชำระเงินออนไลน์ช่วยให้ระบบรับผลชำระเงินอัตโนมัติ",
          id: "Rekening bank menerima uang; Pembayaran Online membantu sistem menerima hasil pembayaran otomatis",
          ms: "Akaun bank menerima wang; Bayaran Online membantu sistem menerima keputusan bayaran secara automatik",
        },
        correct: true,
      },
      {
        key: "B",
        text: {
          vi: "Hai mục này giống hệt nhau, dùng mục nào cũng được",
          en: "They are exactly the same, so either one is fine",
          zh: "两者完全一样，用哪个都可以",
          th: "สองอย่างนี้เหมือนกันทุกอย่าง ใช้อันไหนก็ได้",
          id: "Keduanya sama persis, jadi bisa memakai salah satu",
          ms: "Kedua-duanya sama sepenuhnya, jadi mana-mana pun boleh",
        },
        correct: false,
      },
      {
        key: "C",
        text: {
          vi: "Thanh toán online chỉ dùng để lưu số tài khoản",
          en: "Online Payment is only used to store account numbers",
          zh: "在线支付只用于保存账号",
          th: "การชำระเงินออนไลน์ใช้เก็บเลขบัญชีเท่านั้น",
          id: "Pembayaran Online hanya untuk menyimpan nomor rekening",
          ms: "Bayaran Online hanya untuk menyimpan nombor akaun",
        },
        correct: false,
      },
      {
        key: "D",
        text: {
          vi: "Có tài khoản ngân hàng thì hệ thống luôn tự xác nhận tiền",
          en: "Having a bank account means the system always confirms money automatically",
          zh: "有银行账户就表示系统一定会自动确认收款",
          th: "มีบัญชีธนาคารแล้วระบบจะยืนยันเงินให้อัตโนมัติเสมอ",
          id: "Memiliki rekening bank berarti sistem selalu mengonfirmasi uang otomatis",
          ms: "Mempunyai akaun bank bermaksud sistem sentiasa mengesahkan wang secara automatik",
        },
        correct: false,
      },
    ],
    explanation: {
      vi: "Tài khoản ngân hàng cho biết tiền về đâu. Thanh toán online là kết nối giúp hệ thống tự nhận kết quả thanh toán.",
      en: "A bank account tells where money goes. Online Payment is the connection that lets the system receive payment results.",
      zh: "银行账户说明钱到哪里。在线支付是让系统接收付款结果的连接。",
      th: "บัญชีธนาคารบอกว่าเงินเข้าไหน ส่วนการชำระเงินออนไลน์คือการเชื่อมต่อให้ระบบรับผลชำระเงิน",
      id: "Rekening bank menunjukkan ke mana uang masuk. Pembayaran Online adalah koneksi agar sistem menerima hasil pembayaran.",
      ms: "Akaun bank menunjukkan wang masuk ke mana. Bayaran Online ialah sambungan supaya sistem menerima keputusan bayaran.",
    },
  });
}

await fs.writeFile(centerFile, `export default ${JSON.stringify(course, null, 2)};\n`, "utf8");
console.log(`added/verified ${lessonSlug}`);
