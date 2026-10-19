export default {
  "role": "ACCOUNTANT",
  "slug": "moovpark-for-accountant",
  "coverImageUrl": "https://storage.googleapis.com/moovpark-media/web/academy-banners/accounting-finance.webp",
  "accessMode": "ROLE_LOCKED",
  "level": "BEGINNER",
  "sortOrder": 70,
  "title": {
    "vi": "Kế toán vận hành thu tiền, hóa đơn và bảng lương",
    "en": "Collection, invoice, and payroll operations",
    "zh": "会计培训：Kế toán vận hành thu tiền, hóa đơn và bảng lương",
    "th": "บทเรียนบัญชี: Kế toán vận hành thu tiền, hóa đơn và bảng lương",
    "id": "Pelatihan akuntan: Kế toán vận hành thu tiền, hóa đơn và bảng lương",
    "ms": "Latihan akauntan: Kế toán vận hành thu tiền, hóa đơn và bảng lương"
  },
  "summary": {
    "vi": "Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.",
    "en": "Reconcile receivables, transactions, VAT, and payroll within permission.",
    "zh": "会计培训：Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.",
    "th": "บทเรียนบัญชี: Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.",
    "id": "Pelatihan akuntan: Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.",
    "ms": "Latihan akauntan: Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi."
  },
  "description": {
    "vi": "Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.",
    "en": "Tenant ACCOUNTANT training for collection, invoices/VAT, subscription, root/branch payroll, and personal payslips without mixing SYSTEM_ACCOUNTANT duties.",
    "zh": "会计培训：Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.",
    "th": "บทเรียนบัญชี: Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.",
    "id": "Pelatihan akuntan: Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.",
    "ms": "Latihan akauntan: Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT."
  },
  "chapters": [
    {
      "slug": "accountant-receivables",
      "title": {
        "vi": "Phạm vi kế toán và khoản phải thu",
        "en": "Accounting scope and receivables",
        "zh": "会计培训：Phạm vi kế toán và khoản phải thu",
        "th": "บทเรียนบัญชี: Phạm vi kế toán và khoản phải thu",
        "id": "Pelatihan akuntan: Phạm vi kế toán và khoản phải thu",
        "ms": "Latihan akauntan: Phạm vi kế toán và khoản phải thu"
      },
      "lessons": [
        {
          "slug": "accountant-receivables",
          "title": {
            "vi": "Phạm vi kế toán và khoản phải thu",
            "en": "Accounting scope and receivables",
            "zh": "会计培训：Phạm vi kế toán và khoản phải thu",
            "th": "บทเรียนบัญชี: Phạm vi kế toán và khoản phải thu",
            "id": "Pelatihan akuntan: Phạm vi kế toán và khoản phải thu",
            "ms": "Latihan akauntan: Phạm vi kế toán và khoản phải thu"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Phạm vi kế toán và khoản phải thu\n\n### Đọc khoản phải thu đúng trạng thái\n\n#### Mục tiêu\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### Màn hình và dữ liệu\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### Quy trình thao tác\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n### Lỗi cần tránh\n\n- Không đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển.",
            "en": "## Accounting scope and receivables\n\n### Read receivables by status\n\n#### Goal\n\nTenant ACCOUNTANT starts in Finance rather than a role dashboard. Receivables tracks tuition charges by learner, parent, class, plan, due date, and branch. It shows what should be collected but is not the place to edit tuition or confirm money.\n\n#### Screen and data\n\nRead DRAFT, DUE, PAID, and CANCELLED. OVERDUE means a DUE charge past its due date. Summary cards show due, overdue, and paid counts and totals. pendingProof and pendingIntent indicate manual evidence or an online attempt waiting for resolution.\n\n#### Operating workflow\n\n- Select the correct branch when root scope covers the tree.\n- Filter DUE and OVERDUE.\n- Search by learner, parent, or charge.\n- Check pending evidence before concluding unpaid.\n- Open Transactions for the payment attempt.\n\n#### Mistakes to avoid\n\nDo not mark a charge paid because a parent says money was sent. Do not treat an image as final proof or create a replacement charge before understanding the source record.",
            "zh": "## 会计培训：Phạm vi kế toán và khoản phải thu\n\n### 会计培训：Đọc khoản phải thu đúng trạng thái\n\n#### 目标\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### 页面与数据\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### 操作流程\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n#### 应避免的错误\n\nKhông đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển. Không lấy ảnh chụp làm kết luận cuối và không tạo thêm khoản phải thu để bù cho dữ liệu chưa hiểu rõ. Hãy đối chiếu giao dịch và sao kê trước.",
            "th": "## บทเรียนบัญชี: Phạm vi kế toán và khoản phải thu\n\n### บทเรียนบัญชี: Đọc khoản phải thu đúng trạng thái\n\n#### เป้าหมาย\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### หน้าจอและข้อมูล\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### ขั้นตอนการทำงาน\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nKhông đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển. Không lấy ảnh chụp làm kết luận cuối và không tạo thêm khoản phải thu để bù cho dữ liệu chưa hiểu rõ. Hãy đối chiếu giao dịch và sao kê trước.",
            "id": "## Pelatihan akuntan: Phạm vi kế toán và khoản phải thu\n\n### Pelatihan akuntan: Đọc khoản phải thu đúng trạng thái\n\n#### Tujuan\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### Layar dan data\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### Alur kerja\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n#### Kesalahan yang dihindari\n\nKhông đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển. Không lấy ảnh chụp làm kết luận cuối và không tạo thêm khoản phải thu để bù cho dữ liệu chưa hiểu rõ. Hãy đối chiếu giao dịch và sao kê trước.",
            "ms": "## Latihan akauntan: Phạm vi kế toán và khoản phải thu\n\n### Latihan akauntan: Đọc khoản phải thu đúng trạng thái\n\n#### Matlamat\n\nACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.\n\n#### Skrin dan data\n\nĐọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.\n\n#### Aliran kerja\n\n- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.\n\n#### Kesilapan yang dielakkan\n\nKhông đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển. Không lấy ảnh chụp làm kết luận cuối và không tạo thêm khoản phải thu để bù cho dữ liệu chưa hiểu rõ. Hãy đối chiếu giao dịch và sao kê trước."
          },
          "practicePath": "/admin/receivables",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "OVERDUE nghĩa là gì?",
              "en": "What does OVERDUE mean?",
              "zh": "会计培训：OVERDUE nghĩa là gì?",
              "th": "บทเรียนบัญชี: OVERDUE nghĩa là gì?",
              "id": "Pelatihan akuntan: OVERDUE nghĩa là gì?",
              "ms": "Latihan akauntan: OVERDUE nghĩa là gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khoản DUE đã quá hạn",
                  "en": "A DUE charge past its due date",
                  "zh": "会计培训：Khoản DUE đã quá hạn",
                  "th": "บทเรียนบัญชี: Khoản DUE đã quá hạn",
                  "id": "Pelatihan akuntan: Khoản DUE đã quá hạn",
                  "ms": "Latihan akauntan: Khoản DUE đã quá hạn"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 1: A DUE charge past its due date is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 1: Khoản DUE đã quá hạn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "pendingProof cho biết gì?",
              "en": "What does pendingProof indicate?",
              "zh": "会计培训：pendingProof cho biết gì?",
              "th": "บทเรียนบัญชี: pendingProof cho biết gì?",
              "id": "Pelatihan akuntan: pendingProof cho biết gì?",
              "ms": "Latihan akauntan: pendingProof cho biết gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Có bằng chứng chuyển khoản đang chờ xử lý",
                  "en": "Manual payment evidence is waiting",
                  "zh": "会计培训：Có bằng chứng chuyển khoản đang chờ xử lý",
                  "th": "บทเรียนบัญชี: Có bằng chứng chuyển khoản đang chờ xử lý",
                  "id": "Pelatihan akuntan: Có bằng chứng chuyển khoản đang chờ xử lý",
                  "ms": "Latihan akauntan: Có bằng chứng chuyển khoản đang chờ xử lý"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 2: Manual payment evidence is waiting is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 2: Có bằng chứng chuyển khoản đang chờ xử lý là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Muốn xem lần thanh toán cụ thể nên đi đâu?",
              "en": "Where are payment attempts inspected?",
              "zh": "会计培训：Muốn xem lần thanh toán cụ thể nên đi đâu?",
              "th": "บทเรียนบัญชี: Muốn xem lần thanh toán cụ thể nên đi đâu?",
              "id": "Pelatihan akuntan: Muốn xem lần thanh toán cụ thể nên đi đâu?",
              "ms": "Latihan akauntan: Muốn xem lần thanh toán cụ thể nên đi đâu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Giao dịch",
                  "en": "Transactions",
                  "zh": "会计培训：Giao dịch",
                  "th": "บทเรียนบัญชี: Giao dịch",
                  "id": "Pelatihan akuntan: Giao dịch",
                  "ms": "Latihan akauntan: Giao dịch"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 3: Transactions is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 3: Giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Receivables dùng để làm gì?",
              "en": "What is Receivables for?",
              "zh": "会计培训：Receivables dùng để làm gì?",
              "th": "บทเรียนบัญชี: Receivables dùng để làm gì?",
              "id": "Pelatihan akuntan: Receivables dùng để làm gì?",
              "ms": "Latihan akauntan: Receivables dùng để làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Theo dõi nghĩa vụ thu và trạng thái",
                  "en": "Track collection obligations and status",
                  "zh": "会计培训：Theo dõi nghĩa vụ thu và trạng thái",
                  "th": "บทเรียนบัญชี: Theo dõi nghĩa vụ thu và trạng thái",
                  "id": "Pelatihan akuntan: Theo dõi nghĩa vụ thu và trạng thái",
                  "ms": "Latihan akauntan: Theo dõi nghĩa vụ thu và trạng thái"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 4: Track collection obligations and status is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 4: Theo dõi nghĩa vụ thu và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Tài khoản root cần kiểm gì trước khi đọc số liệu?",
              "en": "What should root scope check first?",
              "zh": "会计培训：Tài khoản root cần kiểm gì trước khi đọc số liệu?",
              "th": "บทเรียนบัญชี: Tài khoản root cần kiểm gì trước khi đọc số liệu?",
              "id": "Pelatihan akuntan: Tài khoản root cần kiểm gì trước khi đọc số liệu?",
              "ms": "Latihan akauntan: Tài khoản root cần kiểm gì trước khi đọc số liệu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chi nhánh đang chọn",
                  "en": "The selected branch",
                  "zh": "会计培训：Chi nhánh đang chọn",
                  "th": "บทเรียนบัญชี: Chi nhánh đang chọn",
                  "id": "Pelatihan akuntan: Chi nhánh đang chọn",
                  "ms": "Latihan akauntan: Chi nhánh đang chọn"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 5: The selected branch is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 5: Chi nhánh đang chọn là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Phụ huynh báo đã chuyển tiền thì làm gì?",
              "en": "What follows a parent's payment claim?",
              "zh": "会计培训：Phụ huynh báo đã chuyển tiền thì làm gì?",
              "th": "บทเรียนบัญชี: Phụ huynh báo đã chuyển tiền thì làm gì?",
              "id": "Pelatihan akuntan: Phụ huynh báo đã chuyển tiền thì làm gì?",
              "ms": "Latihan akauntan: Phụ huynh báo đã chuyển tiền thì làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Đối chiếu giao dịch và sao kê",
                  "en": "Reconcile the transaction and bank statement",
                  "zh": "会计培训：Đối chiếu giao dịch và sao kê",
                  "th": "บทเรียนบัญชี: Đối chiếu giao dịch và sao kê",
                  "id": "Pelatihan akuntan: Đối chiếu giao dịch và sao kê",
                  "ms": "Latihan akauntan: Đối chiếu giao dịch và sao kê"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 6: Reconcile the transaction and bank statement is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 6: Đối chiếu giao dịch và sao kê là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-transactions",
      "title": {
        "vi": "Đối chiếu giao dịch và chuyển khoản tay",
        "en": "Transactions and manual transfers",
        "zh": "会计培训：Đối chiếu giao dịch và chuyển khoản tay",
        "th": "บทเรียนบัญชี: Đối chiếu giao dịch và chuyển khoản tay",
        "id": "Pelatihan akuntan: Đối chiếu giao dịch và chuyển khoản tay",
        "ms": "Latihan akauntan: Đối chiếu giao dịch và chuyển khoản tay"
      },
      "lessons": [
        {
          "slug": "accountant-transactions",
          "title": {
            "vi": "Đối chiếu giao dịch và chuyển khoản tay",
            "en": "Transactions and manual transfers",
            "zh": "会计培训：Đối chiếu giao dịch và chuyển khoản tay",
            "th": "บทเรียนบัญชี: Đối chiếu giao dịch và chuyển khoản tay",
            "id": "Pelatihan akuntan: Đối chiếu giao dịch và chuyển khoản tay",
            "ms": "Latihan akauntan: Đối chiếu giao dịch và chuyển khoản tay"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Đối chiếu giao dịch và chuyển khoản tay\n\n### Đọc giao dịch online và manual\n\n#### Mục tiêu\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### Màn hình và dữ liệu\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### Quy trình thao tác\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n### Lỗi cần tránh\n\n- PENDING không phải đã thu tiền.",
            "en": "## Transactions and manual transfers\n\n### Read online and manual transactions\n\n#### Goal\n\nTransactions combines online attempts and manual transfers. ACCOUNTANT reads kind, source, payer, amount, method, reference, branch, and time to reconstruct the payment accurately.\n\n#### Screen and data\n\nAll includes PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED, and REJECTED. Manual Transfer is the evidence queue. The old manual-payments route remains only as a deep link; training should enter through Transactions.\n\n#### Operating workflow\n\n- Filter kind and status.\n- Open the source charge and reference.\n- Treat only online SUCCEEDED as success.\n- For manual evidence, reconcile image, statement, amount, receiving account, and sender.\n- Confirm or reject only within permission and provide a rejection reason.\n\n#### Mistakes to avoid\n\nPENDING is not paid. An image can be forged, mismatched, or duplicate an online success. Never confirm manual evidence when the source was already paid through another channel.",
            "zh": "## 会计培训：Đối chiếu giao dịch và chuyển khoản tay\n\n### 会计培训：Đọc giao dịch online và manual\n\n#### 目标\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### 页面与数据\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### 操作流程\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n#### 应避免的错误\n\nPENDING không phải đã thu tiền. Ảnh chuyển khoản có thể giả, sai số tiền hoặc trùng giao dịch online. Nếu khoản gốc đã được thanh toán bằng kênh khác, không xác nhận proof lần nữa.",
            "th": "## บทเรียนบัญชี: Đối chiếu giao dịch và chuyển khoản tay\n\n### บทเรียนบัญชี: Đọc giao dịch online và manual\n\n#### เป้าหมาย\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### หน้าจอและข้อมูล\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### ขั้นตอนการทำงาน\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nPENDING không phải đã thu tiền. Ảnh chuyển khoản có thể giả, sai số tiền hoặc trùng giao dịch online. Nếu khoản gốc đã được thanh toán bằng kênh khác, không xác nhận proof lần nữa.",
            "id": "## Pelatihan akuntan: Đối chiếu giao dịch và chuyển khoản tay\n\n### Pelatihan akuntan: Đọc giao dịch online và manual\n\n#### Tujuan\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### Layar dan data\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### Alur kerja\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n#### Kesalahan yang dihindari\n\nPENDING không phải đã thu tiền. Ảnh chuyển khoản có thể giả, sai số tiền hoặc trùng giao dịch online. Nếu khoản gốc đã được thanh toán bằng kênh khác, không xác nhận proof lần nữa.",
            "ms": "## Latihan akauntan: Đối chiếu giao dịch và chuyển khoản tay\n\n### Latihan akauntan: Đọc giao dịch online và manual\n\n#### Matlamat\n\nHub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.\n\n#### Skrin dan data\n\nTab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.\n\n#### Aliran kerja\n\n- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.\n\n#### Kesilapan yang dielakkan\n\nPENDING không phải đã thu tiền. Ảnh chuyển khoản có thể giả, sai số tiền hoặc trùng giao dịch online. Nếu khoản gốc đã được thanh toán bằng kênh khác, không xác nhận proof lần nữa."
          },
          "practicePath": "/admin/transactions",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 300
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Trạng thái online nào thể hiện thành công?",
              "en": "Which online status means success?",
              "zh": "会计培训：Trạng thái online nào thể hiện thành công?",
              "th": "บทเรียนบัญชี: Trạng thái online nào thể hiện thành công?",
              "id": "Pelatihan akuntan: Trạng thái online nào thể hiện thành công?",
              "ms": "Latihan akauntan: Trạng thái online nào thể hiện thành công?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "SUCCEEDED",
                  "en": "SUCCEEDED",
                  "zh": "会计培训：SUCCEEDED",
                  "th": "บทเรียนบัญชี: SUCCEEDED",
                  "id": "Pelatihan akuntan: SUCCEEDED",
                  "ms": "Latihan akauntan: SUCCEEDED"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 7: SUCCEEDED is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 7: SUCCEEDED là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "PENDING có nghĩa đã nhận tiền chưa?",
              "en": "Does PENDING mean money was received?",
              "zh": "会计培训：PENDING có nghĩa đã nhận tiền chưa?",
              "th": "บทเรียนบัญชี: PENDING có nghĩa đã nhận tiền chưa?",
              "id": "Pelatihan akuntan: PENDING có nghĩa đã nhận tiền chưa?",
              "ms": "Latihan akauntan: PENDING có nghĩa đã nhận tiền chưa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chưa",
                  "en": "No",
                  "zh": "会计培训：Chưa",
                  "th": "บทเรียนบัญชี: Chưa",
                  "id": "Pelatihan akuntan: Chưa",
                  "ms": "Latihan akauntan: Chưa"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 8: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 8: Chưa là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Tab Chuyển khoản tay chứa gì?",
              "en": "What is in Manual Transfer?",
              "zh": "会计培训：Tab Chuyển khoản tay chứa gì?",
              "th": "บทเรียนบัญชี: Tab Chuyển khoản tay chứa gì?",
              "id": "Pelatihan akuntan: Tab Chuyển khoản tay chứa gì?",
              "ms": "Latihan akauntan: Tab Chuyển khoản tay chứa gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Hàng chờ bằng chứng chuyển khoản",
                  "en": "The manual evidence queue",
                  "zh": "会计培训：Hàng chờ bằng chứng chuyển khoản",
                  "th": "บทเรียนบัญชี: Hàng chờ bằng chứng chuyển khoản",
                  "id": "Pelatihan akuntan: Hàng chờ bằng chứng chuyển khoản",
                  "ms": "Latihan akauntan: Hàng chờ bằng chứng chuyển khoản"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 9: The manual evidence queue is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 9: Hàng chờ bằng chứng chuyển khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Trước khi xác nhận ảnh cần làm gì?",
              "en": "What precedes confirming an image?",
              "zh": "会计培训：Trước khi xác nhận ảnh cần làm gì?",
              "th": "บทเรียนบัญชี: Trước khi xác nhận ảnh cần làm gì?",
              "id": "Pelatihan akuntan: Trước khi xác nhận ảnh cần làm gì?",
              "ms": "Latihan akauntan: Trước khi xác nhận ảnh cần làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Khớp sao kê, số tiền và tài khoản nhận",
                  "en": "Match statement, amount, and receiving account",
                  "zh": "会计培训：Khớp sao kê, số tiền và tài khoản nhận",
                  "th": "บทเรียนบัญชี: Khớp sao kê, số tiền và tài khoản nhận",
                  "id": "Pelatihan akuntan: Khớp sao kê, số tiền và tài khoản nhận",
                  "ms": "Latihan akauntan: Khớp sao kê, số tiền và tài khoản nhận"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 10: Match statement, amount, and receiving account is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 10: Khớp sao kê, số tiền và tài khoản nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khi từ chối proof cần gì?",
              "en": "What is required to reject evidence?",
              "zh": "会计培训：Khi từ chối proof cần gì?",
              "th": "บทเรียนบัญชี: Khi từ chối proof cần gì?",
              "id": "Pelatihan akuntan: Khi từ chối proof cần gì?",
              "ms": "Latihan akauntan: Khi từ chối proof cần gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Lý do rõ ràng",
                  "en": "A clear reason",
                  "zh": "会计培训：Lý do rõ ràng",
                  "th": "บทเรียนบัญชี: Lý do rõ ràng",
                  "id": "Pelatihan akuntan: Lý do rõ ràng",
                  "ms": "Latihan akauntan: Lý do rõ ràng"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 11: A clear reason is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 11: Lý do rõ ràng là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khoản đã trả online thì xử lý proof chờ thế nào?",
              "en": "What happens to pending evidence after online payment?",
              "zh": "会计培训：Khoản đã trả online thì xử lý proof chờ thế nào?",
              "th": "บทเรียนบัญชี: Khoản đã trả online thì xử lý proof chờ thế nào?",
              "id": "Pelatihan akuntan: Khoản đã trả online thì xử lý proof chờ thế nào?",
              "ms": "Latihan akauntan: Khoản đã trả online thì xử lý proof chờ thế nào?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không xác nhận trùng và từ chối phù hợp",
                  "en": "Avoid duplicate confirmation and reject appropriately",
                  "zh": "会计培训：Không xác nhận trùng và từ chối phù hợp",
                  "th": "บทเรียนบัญชี: Không xác nhận trùng và từ chối phù hợp",
                  "id": "Pelatihan akuntan: Không xác nhận trùng và từ chối phù hợp",
                  "ms": "Latihan akauntan: Không xác nhận trùng và từ chối phù hợp"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 12: Avoid duplicate confirmation and reject appropriately is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 12: Không xác nhận trùng và từ chối phù hợp là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-invoices-vat",
      "title": {
        "vi": "Hóa đơn và yêu cầu VAT",
        "en": "Invoices and VAT requests",
        "zh": "会计培训：Hóa đơn và yêu cầu VAT",
        "th": "บทเรียนบัญชี: Hóa đơn và yêu cầu VAT",
        "id": "Pelatihan akuntan: Hóa đơn và yêu cầu VAT",
        "ms": "Latihan akauntan: Hóa đơn và yêu cầu VAT"
      },
      "lessons": [
        {
          "slug": "accountant-invoices-and-vat",
          "title": {
            "vi": "Hóa đơn và yêu cầu VAT",
            "en": "Invoices and VAT requests",
            "zh": "会计培训：Hóa đơn và yêu cầu VAT",
            "th": "บทเรียนบัญชี: Hóa đơn và yêu cầu VAT",
            "id": "Pelatihan akuntan: Hóa đơn và yêu cầu VAT",
            "ms": "Latihan akauntan: Hóa đơn và yêu cầu VAT"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Hóa đơn và yêu cầu VAT\n\n### Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### Mục tiêu\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### Màn hình và dữ liệu\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### Quy trình thao tác\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n### Lỗi cần tránh\n\n- ACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration.",
            "en": "## Invoices and VAT requests\n\n### Reconcile invoices and mark VAT issued\n\n#### Goal\n\nInvoices is now a hub with Invoices and VAT Requests. Invoices shows tuition/MoovPass documents, source, payer, amount, status, and evidence. VAT Requests collects requests originating from Guest Orders and Event Registrations for external issuance.\n\n#### Screen and data\n\nVerify company name, tax code, address, delivery email, source, and reference. MoovPark does not generate a legally signed e-invoice; marking issued records completion in an external invoicing product.\n\n#### Operating workflow\n\n- Select the correct tab and branch.\n- Reconcile the invoice with its charge and transaction.\n- Verify company details.\n- Issue the legal document externally.\n- Then mark Issued in MoovPark.\n\n#### Mistakes to avoid\n\nAccess to VAT requests does not grant operational access to Guest Orders or Event Registrations. Never mark Issued merely to clear the queue.",
            "zh": "## 会计培训：Hóa đơn và yêu cầu VAT\n\n### 会计培训：Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### 目标\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### 页面与数据\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### 操作流程\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n#### 应避免的错误\n\nACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration. Không đánh dấu Issued để dọn hàng chờ khi hóa đơn thật chưa phát hành.",
            "th": "## บทเรียนบัญชี: Hóa đơn và yêu cầu VAT\n\n### บทเรียนบัญชี: Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### เป้าหมาย\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### หน้าจอและข้อมูล\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### ขั้นตอนการทำงาน\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration. Không đánh dấu Issued để dọn hàng chờ khi hóa đơn thật chưa phát hành.",
            "id": "## Pelatihan akuntan: Hóa đơn và yêu cầu VAT\n\n### Pelatihan akuntan: Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### Tujuan\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### Layar dan data\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### Alur kerja\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n#### Kesalahan yang dihindari\n\nACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration. Không đánh dấu Issued để dọn hàng chờ khi hóa đơn thật chưa phát hành.",
            "ms": "## Latihan akauntan: Hóa đơn và yêu cầu VAT\n\n### Latihan akauntan: Đối chiếu hóa đơn và đánh dấu VAT đã xuất\n\n#### Matlamat\n\nTrang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.\n\n#### Skrin dan data\n\nỞ yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.\n\n#### Aliran kerja\n\n- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.\n\n#### Kesilapan yang dielakkan\n\nACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration. Không đánh dấu Issued để dọn hàng chờ khi hóa đơn thật chưa phát hành."
          },
          "practicePath": "/admin/invoices",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Trang Invoices hiện có những tab nào?",
              "en": "Which tabs are in Invoices?",
              "zh": "会计培训：Trang Invoices hiện có những tab nào?",
              "th": "บทเรียนบัญชี: Trang Invoices hiện có những tab nào?",
              "id": "Pelatihan akuntan: Trang Invoices hiện có những tab nào?",
              "ms": "Latihan akauntan: Trang Invoices hiện có những tab nào?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Invoices và VAT Requests",
                  "en": "Invoices and VAT Requests",
                  "zh": "会计培训：Invoices và VAT Requests",
                  "th": "บทเรียนบัญชี: Invoices và VAT Requests",
                  "id": "Pelatihan akuntan: Invoices và VAT Requests",
                  "ms": "Latihan akauntan: Invoices và VAT Requests"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 13: Invoices and VAT Requests is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 13: Invoices và VAT Requests là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "MoovPark có tự phát hành hóa đơn VAT hợp pháp không?",
              "en": "Does MoovPark issue the legal VAT invoice?",
              "zh": "会计培训：MoovPark có tự phát hành hóa đơn VAT hợp pháp không?",
              "th": "บทเรียนบัญชี: MoovPark có tự phát hành hóa đơn VAT hợp pháp không?",
              "id": "Pelatihan akuntan: MoovPark có tự phát hành hóa đơn VAT hợp pháp không?",
              "ms": "Latihan akauntan: MoovPark có tự phát hành hóa đơn VAT hợp pháp không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, hiện chỉ theo dõi trạng thái",
                  "en": "No, it currently tracks status",
                  "zh": "会计培训：Không, hiện chỉ theo dõi trạng thái",
                  "th": "บทเรียนบัญชี: Không, hiện chỉ theo dõi trạng thái",
                  "id": "Pelatihan akuntan: Không, hiện chỉ theo dõi trạng thái",
                  "ms": "Latihan akauntan: Không, hiện chỉ theo dõi trạng thái"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 14: No, it currently tracks status is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 14: Không, hiện chỉ theo dõi trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khi nào đánh dấu Issued?",
              "en": "When is Issued marked?",
              "zh": "会计培训：Khi nào đánh dấu Issued?",
              "th": "บทเรียนบัญชี: Khi nào đánh dấu Issued?",
              "id": "Pelatihan akuntan: Khi nào đánh dấu Issued?",
              "ms": "Latihan akauntan: Khi nào đánh dấu Issued?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sau khi hóa đơn thật đã phát hành",
                  "en": "After the legal invoice is issued",
                  "zh": "会计培训：Sau khi hóa đơn thật đã phát hành",
                  "th": "บทเรียนบัญชี: Sau khi hóa đơn thật đã phát hành",
                  "id": "Pelatihan akuntan: Sau khi hóa đơn thật đã phát hành",
                  "ms": "Latihan akauntan: Sau khi hóa đơn thật đã phát hành"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 15: After the legal invoice is issued is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 15: Sau khi hóa đơn thật đã phát hành là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "VAT request cần kiểm thông tin nào?",
              "en": "What should a VAT request verify?",
              "zh": "会计培训：VAT request cần kiểm thông tin nào?",
              "th": "บทเรียนบัญชี: VAT request cần kiểm thông tin nào?",
              "id": "Pelatihan akuntan: VAT request cần kiểm thông tin nào?",
              "ms": "Latihan akauntan: VAT request cần kiểm thông tin nào?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Doanh nghiệp, mã số thuế, địa chỉ và email",
                  "en": "Company, tax code, address, and email",
                  "zh": "会计培训：Doanh nghiệp, mã số thuế, địa chỉ và email",
                  "th": "บทเรียนบัญชี: Doanh nghiệp, mã số thuế, địa chỉ và email",
                  "id": "Pelatihan akuntan: Doanh nghiệp, mã số thuế, địa chỉ và email",
                  "ms": "Latihan akauntan: Doanh nghiệp, mã số thuế, địa chỉ và email"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 16: Company, tax code, address, and email is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 16: Doanh nghiệp, mã số thuế, địa chỉ và email là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Kế toán có vận hành Guest Order không?",
              "en": "Does Accounting operate Guest Orders?",
              "zh": "会计培训：Kế toán có vận hành Guest Order không?",
              "th": "บทเรียนบัญชี: Kế toán có vận hành Guest Order không?",
              "id": "Pelatihan akuntan: Kế toán có vận hành Guest Order không?",
              "ms": "Latihan akauntan: Kế toán có vận hành Guest Order không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không, chỉ xử lý yêu cầu VAT phát sinh",
                  "en": "No, it only handles the resulting VAT request",
                  "zh": "会计培训：Không, chỉ xử lý yêu cầu VAT phát sinh",
                  "th": "บทเรียนบัญชี: Không, chỉ xử lý yêu cầu VAT phát sinh",
                  "id": "Pelatihan akuntan: Không, chỉ xử lý yêu cầu VAT phát sinh",
                  "ms": "Latihan akauntan: Không, chỉ xử lý yêu cầu VAT phát sinh"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 17: No, it only handles the resulting VAT request is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 17: Không, chỉ xử lý yêu cầu VAT phát sinh là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Route VAT riêng nên dùng thế nào khi quay?",
              "en": "How should the separate VAT route be treated in recording?",
              "zh": "会计培训：Route VAT riêng nên dùng thế nào khi quay?",
              "th": "บทเรียนบัญชี: Route VAT riêng nên dùng thế nào khi quay?",
              "id": "Pelatihan akuntan: Route VAT riêng nên dùng thế nào khi quay?",
              "ms": "Latihan akauntan: Route VAT riêng nên dùng thế nào khi quay?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dùng tab VAT trong Invoices làm luồng chính",
                  "en": "Use the VAT tab in Invoices as the main flow",
                  "zh": "会计培训：Dùng tab VAT trong Invoices làm luồng chính",
                  "th": "บทเรียนบัญชี: Dùng tab VAT trong Invoices làm luồng chính",
                  "id": "Pelatihan akuntan: Dùng tab VAT trong Invoices làm luồng chính",
                  "ms": "Latihan akauntan: Dùng tab VAT trong Invoices làm luồng chính"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 18: Use the VAT tab in Invoices as the main flow is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 18: Dùng tab VAT trong Invoices làm luồng chính là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-subscription",
      "title": {
        "vi": "Subscription và VAT của gói nền tảng",
        "en": "Subscription and platform-plan VAT",
        "zh": "会计培训：Subscription và VAT của gói nền tảng",
        "th": "บทเรียนบัญชี: Subscription và VAT của gói nền tảng",
        "id": "Pelatihan akuntan: Subscription và VAT của gói nền tảng",
        "ms": "Latihan akauntan: Subscription và VAT của gói nền tảng"
      },
      "lessons": [
        {
          "slug": "accountant-subscription",
          "title": {
            "vi": "Subscription và VAT của gói nền tảng",
            "en": "Subscription and platform-plan VAT",
            "zh": "会计培训：Subscription và VAT của gói nền tảng",
            "th": "บทเรียนบัญชี: Subscription và VAT của gói nền tảng",
            "id": "Pelatihan akuntan: Subscription và VAT của gói nền tảng",
            "ms": "Latihan akauntan: Subscription và VAT của gói nền tảng"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Subscription và VAT của gói nền tảng\n\n### Đối chiếu lịch sử mua gói\n\n#### Mục tiêu\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### Màn hình và dữ liệu\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### Quy trình thao tác\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n### Lỗi cần tránh\n\n- Không trộn chi phí phần mềm với khoản thu của học viên.",
            "en": "## Subscription and platform-plan VAT\n\n### Reconcile subscription purchases\n\n#### Goal\n\nSubscription is the tenant's MoovPark plan cost, separate from family tuition and MoovPass receivables. Tenant ACCOUNTANT uses it to read plan, term, amount, purchase status, and the tenant's VAT history.\n\n#### Screen and data\n\nRead Purchase History by time, plan, amount, and status. Verify tenant company details and VAT processing. This is not the platform-wide subscription invoice screen owned by SYSTEM_ACCOUNTANT.\n\n#### Operating workflow\n\n- Open the correct purchase.\n- Match plan, term, amount, and status.\n- Verify tenant VAT data.\n- Report a mismatch with its reference.\n- Never infer tuition payment from subscription history.\n\n#### Mistakes to avoid\n\nDo not mix software expense with student collections or train tenant ACCOUNTANT to access platform revenue, SYSTEM_ACCOUNTANT tools, or another tenant's invoice.",
            "zh": "## 会计培训：Subscription và VAT của gói nền tảng\n\n### 会计培训：Đối chiếu lịch sử mua gói\n\n#### 目标\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### 页面与数据\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### 操作流程\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n#### 应避免的错误\n\nKhông trộn chi phí phần mềm với khoản thu của học viên. Không dạy ACCOUNTANT tenant truy cập doanh thu toàn nền tảng, tài khoản SYSTEM_ACCOUNTANT hoặc hóa đơn của tenant khác.",
            "th": "## บทเรียนบัญชี: Subscription và VAT của gói nền tảng\n\n### บทเรียนบัญชี: Đối chiếu lịch sử mua gói\n\n#### เป้าหมาย\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### หน้าจอและข้อมูล\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### ขั้นตอนการทำงาน\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nKhông trộn chi phí phần mềm với khoản thu của học viên. Không dạy ACCOUNTANT tenant truy cập doanh thu toàn nền tảng, tài khoản SYSTEM_ACCOUNTANT hoặc hóa đơn của tenant khác.",
            "id": "## Pelatihan akuntan: Subscription và VAT của gói nền tảng\n\n### Pelatihan akuntan: Đối chiếu lịch sử mua gói\n\n#### Tujuan\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### Layar dan data\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### Alur kerja\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n#### Kesalahan yang dihindari\n\nKhông trộn chi phí phần mềm với khoản thu của học viên. Không dạy ACCOUNTANT tenant truy cập doanh thu toàn nền tảng, tài khoản SYSTEM_ACCOUNTANT hoặc hóa đơn của tenant khác.",
            "ms": "## Latihan akauntan: Subscription và VAT của gói nền tảng\n\n### Latihan akauntan: Đối chiếu lịch sử mua gói\n\n#### Matlamat\n\nSubscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.\n\n#### Skrin dan data\n\nĐọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.\n\n#### Aliran kerja\n\n- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.\n\n#### Kesilapan yang dielakkan\n\nKhông trộn chi phí phần mềm với khoản thu của học viên. Không dạy ACCOUNTANT tenant truy cập doanh thu toàn nền tảng, tài khoản SYSTEM_ACCOUNTANT hoặc hóa đơn của tenant khác."
          },
          "practicePath": "/admin/subscription",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Subscription trong khóa này là gì?",
              "en": "What is Subscription in this course?",
              "zh": "会计培训：Subscription trong khóa này là gì?",
              "th": "บทเรียนบัญชี: Subscription trong khóa này là gì?",
              "id": "Pelatihan akuntan: Subscription trong khóa này là gì?",
              "ms": "Latihan akauntan: Subscription trong khóa này là gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gói phần mềm của tenant",
                  "en": "The tenant's software plan",
                  "zh": "会计培训：Gói phần mềm của tenant",
                  "th": "บทเรียนบัญชี: Gói phần mềm của tenant",
                  "id": "Pelatihan akuntan: Gói phần mềm của tenant",
                  "ms": "Latihan akauntan: Gói phần mềm của tenant"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 19: The tenant's software plan is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 19: Gói phần mềm của tenant là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Subscription có phải học phí không?",
              "en": "Is Subscription tuition?",
              "zh": "会计培训：Subscription có phải học phí không?",
              "th": "บทเรียนบัญชี: Subscription có phải học phí không?",
              "id": "Pelatihan akuntan: Subscription có phải học phí không?",
              "ms": "Latihan akauntan: Subscription có phải học phí không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "会计培训：Không",
                  "th": "บทเรียนบัญชี: Không",
                  "id": "Pelatihan akuntan: Không",
                  "ms": "Latihan akauntan: Không"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 20: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 20: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Purchase History cần đối chiếu gì?",
              "en": "What is reconciled in Purchase History?",
              "zh": "会计培训：Purchase History cần đối chiếu gì?",
              "th": "บทเรียนบัญชี: Purchase History cần đối chiếu gì?",
              "id": "Pelatihan akuntan: Purchase History cần đối chiếu gì?",
              "ms": "Latihan akauntan: Purchase History cần đối chiếu gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Gói, kỳ hạn, số tiền và trạng thái",
                  "en": "Plan, term, amount, and status",
                  "zh": "会计培训：Gói, kỳ hạn, số tiền và trạng thái",
                  "th": "บทเรียนบัญชี: Gói, kỳ hạn, số tiền và trạng thái",
                  "id": "Pelatihan akuntan: Gói, kỳ hạn, số tiền và trạng thái",
                  "ms": "Latihan akauntan: Gói, kỳ hạn, số tiền và trạng thái"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 21: Plan, term, amount, and status is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 21: Gói, kỳ hạn, số tiền và trạng thái là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khóa này có dạy SYSTEM_ACCOUNTANT không?",
              "en": "Does this course train SYSTEM_ACCOUNTANT?",
              "zh": "会计培训：Khóa này có dạy SYSTEM_ACCOUNTANT không?",
              "th": "บทเรียนบัญชี: Khóa này có dạy SYSTEM_ACCOUNTANT không?",
              "id": "Pelatihan akuntan: Khóa này có dạy SYSTEM_ACCOUNTANT không?",
              "ms": "Latihan akauntan: Khóa này có dạy SYSTEM_ACCOUNTANT không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "会计培训：Không",
                  "th": "บทเรียนบัญชี: Không",
                  "id": "Pelatihan akuntan: Không",
                  "ms": "Latihan akauntan: Không"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 22: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 22: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Sai lệch purchase nên báo kèm gì?",
              "en": "What identifies a purchase discrepancy?",
              "zh": "会计培训：Sai lệch purchase nên báo kèm gì?",
              "th": "บทเรียนบัญชี: Sai lệch purchase nên báo kèm gì?",
              "id": "Pelatihan akuntan: Sai lệch purchase nên báo kèm gì?",
              "ms": "Latihan akauntan: Sai lệch purchase nên báo kèm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Mã giao dịch",
                  "en": "The transaction reference",
                  "zh": "会计培训：Mã giao dịch",
                  "th": "บทเรียนบัญชี: Mã giao dịch",
                  "id": "Pelatihan akuntan: Mã giao dịch",
                  "ms": "Latihan akauntan: Mã giao dịch"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 23: The transaction reference is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 23: Mã giao dịch là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Có dùng subscription để kết luận học phí đã trả không?",
              "en": "Can subscription history prove tuition payment?",
              "zh": "会计培训：Có dùng subscription để kết luận học phí đã trả không?",
              "th": "บทเรียนบัญชี: Có dùng subscription để kết luận học phí đã trả không?",
              "id": "Pelatihan akuntan: Có dùng subscription để kết luận học phí đã trả không?",
              "ms": "Latihan akauntan: Có dùng subscription để kết luận học phí đã trả không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "会计培训：Không",
                  "th": "บทเรียนบัญชี: Không",
                  "id": "Pelatihan akuntan: Không",
                  "ms": "Latihan akauntan: Không"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 24: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 24: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-payroll-scope",
      "title": {
        "vi": "Payroll root và đề xuất chi nhánh",
        "en": "Root payroll and branch proposals",
        "zh": "会计培训：Payroll root và đề xuất chi nhánh",
        "th": "บทเรียนบัญชี: Payroll root và đề xuất chi nhánh",
        "id": "Pelatihan akuntan: Payroll root và đề xuất chi nhánh",
        "ms": "Latihan akauntan: Payroll root và đề xuất chi nhánh"
      },
      "lessons": [
        {
          "slug": "accountant-payroll-root-and-branch",
          "title": {
            "vi": "Payroll root và đề xuất chi nhánh",
            "en": "Root payroll and branch proposals",
            "zh": "会计培训：Payroll root và đề xuất chi nhánh",
            "th": "บทเรียนบัญชี: Payroll root và đề xuất chi nhánh",
            "id": "Pelatihan akuntan: Payroll root và đề xuất chi nhánh",
            "ms": "Latihan akauntan: Payroll root và đề xuất chi nhánh"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Payroll root và đề xuất chi nhánh\n\n### Quản lý bảng lương tại root\n\n#### Mục tiêu\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### Màn hình và dữ liệu\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### Quy trình thao tác\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n### Gửi đề xuất lương từ chi nhánh\n\n#### Mục tiêu\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### Màn hình và dữ liệu\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### Quy trình thao tác\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n### Lỗi cần tránh\n\n- Không sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền.\n- Không nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương.",
            "en": "## Root payroll and branch proposals\n\n### Manage payroll at root\n\n#### Goal\n\nA root ACCOUNTANT manages compensation, periods, additions, deductions, branch proposals, and payslips within the tenant. Writes require the PAYROLL plan feature; without it, existing data may remain readable while new writes are blocked.\n\n#### Screen and data\n\nThe period sequence is DRAFT, LOCKED, APPROVED, then PAID. Root ACCOUNTANT can manage, approve LOCKED, and mark APPROVED as PAID only after actual transfer. Every adjustment needs a reviewable label and reason.\n\n#### Operating workflow\n\n- Verify compensation and branch proposals.\n- Generate the correct period and payees.\n- Complete DRAFT adjustments.\n- Lock after reconciliation.\n- Approve and mark paid against transfer evidence.\n\n#### Mistakes to avoid\n\nDo not bypass a lock, approve merely to close work, or mark paid before transfer. Sensitive changes need a clear source and actor.\n\n### Submit payroll proposals from a branch\n\n#### Goal\n\nA branch ACCOUNTANT does not manage the master payroll period. With PREPARE_BRANCH_PAYROLL delegated by root, Payroll Preparation submits proposed items for branch staff and tracks review.\n\n#### Screen and data\n\nA proposal includes staff, period, item type, amount, label, note, and PENDING, APPROVED, or REJECTED status. It is not an approved payroll item until root review.\n\n#### Operating workflow\n\n- Select the right staff and period.\n- Choose item type and valid amount.\n- Add a reviewable label and reason.\n- Submit once and track status.\n- Respond to review rather than duplicate the proposal.\n\n#### Mistakes to avoid\n\nDo not claim branch Accounting can lock, approve, or pay the master period. A missing capability is correct authorization behavior.",
            "zh": "## 会计培训：Payroll root và đề xuất chi nhánh\n\n### 会计培训：Quản lý bảng lương tại root\n\n#### 目标\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### 页面与数据\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### 操作流程\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n#### 应避免的错误\n\nKhông sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền. Mọi thay đổi nhạy cảm phải có nguồn và người thực hiện rõ ràng.\n\n### 会计培训：Gửi đề xuất lương từ chi nhánh\n\n#### 目标\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### 页面与数据\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### 操作流程\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n#### 应避免的错误\n\nKhông nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương. Nếu không có capability, việc bị chặn là phân quyền đúng, không phải lỗi hệ thống.",
            "th": "## บทเรียนบัญชี: Payroll root và đề xuất chi nhánh\n\n### บทเรียนบัญชี: Quản lý bảng lương tại root\n\n#### เป้าหมาย\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### หน้าจอและข้อมูล\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### ขั้นตอนการทำงาน\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nKhông sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền. Mọi thay đổi nhạy cảm phải có nguồn và người thực hiện rõ ràng.\n\n### บทเรียนบัญชี: Gửi đề xuất lương từ chi nhánh\n\n#### เป้าหมาย\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### หน้าจอและข้อมูล\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### ขั้นตอนการทำงาน\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nKhông nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương. Nếu không có capability, việc bị chặn là phân quyền đúng, không phải lỗi hệ thống.",
            "id": "## Pelatihan akuntan: Payroll root và đề xuất chi nhánh\n\n### Pelatihan akuntan: Quản lý bảng lương tại root\n\n#### Tujuan\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### Layar dan data\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### Alur kerja\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n#### Kesalahan yang dihindari\n\nKhông sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền. Mọi thay đổi nhạy cảm phải có nguồn và người thực hiện rõ ràng.\n\n### Pelatihan akuntan: Gửi đề xuất lương từ chi nhánh\n\n#### Tujuan\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### Layar dan data\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### Alur kerja\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n#### Kesalahan yang dihindari\n\nKhông nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương. Nếu không có capability, việc bị chặn là phân quyền đúng, không phải lỗi hệ thống.",
            "ms": "## Latihan akauntan: Payroll root và đề xuất chi nhánh\n\n### Latihan akauntan: Quản lý bảng lương tại root\n\n#### Matlamat\n\nACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.\n\n#### Skrin dan data\n\nChuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.\n\n#### Aliran kerja\n\n- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.\n\n#### Kesilapan yang dielakkan\n\nKhông sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền. Mọi thay đổi nhạy cảm phải có nguồn và người thực hiện rõ ràng.\n\n### Latihan akauntan: Gửi đề xuất lương từ chi nhánh\n\n#### Matlamat\n\nACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.\n\n#### Skrin dan data\n\nMỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.\n\n#### Aliran kerja\n\n- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.\n\n#### Kesilapan yang dielakkan\n\nKhông nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương. Nếu không có capability, việc bị chặn là phân quyền đúng, không phải lỗi hệ thống."
          },
          "practicePath": "/admin/payroll",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 600
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "Ai dùng bảng lương tổng tại root?",
              "en": "Who uses master payroll at root?",
              "zh": "会计培训：Ai dùng bảng lương tổng tại root?",
              "th": "บทเรียนบัญชี: Ai dùng bảng lương tổng tại root?",
              "id": "Pelatihan akuntan: Ai dùng bảng lương tổng tại root?",
              "ms": "Latihan akauntan: Ai dùng bảng lương tổng tại root?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chủ trung tâm hoặc ACCOUNTANT root",
                  "en": "The center owner or root ACCOUNTANT",
                  "zh": "会计培训：Chủ trung tâm hoặc ACCOUNTANT root",
                  "th": "บทเรียนบัญชี: Chủ trung tâm hoặc ACCOUNTANT root",
                  "id": "Pelatihan akuntan: Chủ trung tâm hoặc ACCOUNTANT root",
                  "ms": "Latihan akauntan: Chủ trung tâm hoặc ACCOUNTANT root"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 25: The center owner or root ACCOUNTANT is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 25: Chủ trung tâm hoặc ACCOUNTANT root là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Chuỗi trạng thái kỳ lương đúng là gì?",
              "en": "What is the payroll status sequence?",
              "zh": "会计培训：Chuỗi trạng thái kỳ lương đúng là gì?",
              "th": "บทเรียนบัญชี: Chuỗi trạng thái kỳ lương đúng là gì?",
              "id": "Pelatihan akuntan: Chuỗi trạng thái kỳ lương đúng là gì?",
              "ms": "Latihan akauntan: Chuỗi trạng thái kỳ lương đúng là gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "DRAFT → LOCKED → APPROVED → PAID",
                  "en": "DRAFT to LOCKED to APPROVED to PAID",
                  "zh": "会计培训：DRAFT → LOCKED → APPROVED → PAID",
                  "th": "บทเรียนบัญชี: DRAFT → LOCKED → APPROVED → PAID",
                  "id": "Pelatihan akuntan: DRAFT → LOCKED → APPROVED → PAID",
                  "ms": "Latihan akauntan: DRAFT → LOCKED → APPROVED → PAID"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 26: DRAFT to LOCKED to APPROVED to PAID is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 26: DRAFT → LOCKED → APPROVED → PAID là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khi nào đánh dấu PAID?",
              "en": "When is PAID marked?",
              "zh": "会计培训：Khi nào đánh dấu PAID?",
              "th": "บทเรียนบัญชี: Khi nào đánh dấu PAID?",
              "id": "Pelatihan akuntan: Khi nào đánh dấu PAID?",
              "ms": "Latihan akauntan: Khi nào đánh dấu PAID?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Sau khi tiền đã chuyển thật",
                  "en": "After money was actually transferred",
                  "zh": "会计培训：Sau khi tiền đã chuyển thật",
                  "th": "บทเรียนบัญชี: Sau khi tiền đã chuyển thật",
                  "id": "Pelatihan akuntan: Sau khi tiền đã chuyển thật",
                  "ms": "Latihan akauntan: Sau khi tiền đã chuyển thật"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 27: After money was actually transferred is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 27: Sau khi tiền đã chuyển thật là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?",
              "en": "What enables branch payroll preparation?",
              "zh": "会计培训：ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?",
              "th": "บทเรียนบัญชี: ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?",
              "id": "Pelatihan akuntan: ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?",
              "ms": "Latihan akauntan: ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "PREPARE_BRANCH_PAYROLL",
                  "en": "The PREPARE_BRANCH_PAYROLL capability",
                  "zh": "会计培训：PREPARE_BRANCH_PAYROLL",
                  "th": "บทเรียนบัญชี: PREPARE_BRANCH_PAYROLL",
                  "id": "Pelatihan akuntan: PREPARE_BRANCH_PAYROLL",
                  "ms": "Latihan akauntan: PREPARE_BRANCH_PAYROLL"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 28: The PREPARE_BRANCH_PAYROLL capability is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 28: PREPARE_BRANCH_PAYROLL là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Đề xuất PENDING có phải kỳ đã duyệt không?",
              "en": "Is a PENDING proposal approved payroll?",
              "zh": "会计培训：Đề xuất PENDING có phải kỳ đã duyệt không?",
              "th": "บทเรียนบัญชี: Đề xuất PENDING có phải kỳ đã duyệt không?",
              "id": "Pelatihan akuntan: Đề xuất PENDING có phải kỳ đã duyệt không?",
              "ms": "Latihan akauntan: Đề xuất PENDING có phải kỳ đã duyệt không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "会计培训：Không",
                  "th": "บทเรียนบัญชี: Không",
                  "id": "Pelatihan akuntan: Không",
                  "ms": "Latihan akauntan: Không"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 29: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 29: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Thao tác ghi payroll phụ thuộc gì?",
              "en": "What gates payroll writes?",
              "zh": "会计培训：Thao tác ghi payroll phụ thuộc gì?",
              "th": "บทเรียนบัญชี: Thao tác ghi payroll phụ thuộc gì?",
              "id": "Pelatihan akuntan: Thao tác ghi payroll phụ thuộc gì?",
              "ms": "Latihan akauntan: Thao tác ghi payroll phụ thuộc gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Feature PAYROLL của gói",
                  "en": "The plan's PAYROLL feature",
                  "zh": "会计培训：Feature PAYROLL của gói",
                  "th": "บทเรียนบัญชี: Feature PAYROLL của gói",
                  "id": "Pelatihan akuntan: Feature PAYROLL của gói",
                  "ms": "Latihan akauntan: Feature PAYROLL của gói"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 30: The plan's PAYROLL feature is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 30: Feature PAYROLL của gói là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    },
    {
      "slug": "accountant-my-payslip",
      "title": {
        "vi": "Phiếu lương cá nhân và bảo mật",
        "en": "Personal payslip and privacy",
        "zh": "会计培训：Phiếu lương cá nhân và bảo mật",
        "th": "บทเรียนบัญชี: Phiếu lương cá nhân và bảo mật",
        "id": "Pelatihan akuntan: Phiếu lương cá nhân và bảo mật",
        "ms": "Latihan akauntan: Phiếu lương cá nhân và bảo mật"
      },
      "lessons": [
        {
          "slug": "accountant-my-payslip",
          "title": {
            "vi": "Phiếu lương cá nhân và bảo mật",
            "en": "Personal payslip and privacy",
            "zh": "会计培训：Phiếu lương cá nhân và bảo mật",
            "th": "บทเรียนบัญชี: Phiếu lương cá nhân và bảo mật",
            "id": "Pelatihan akuntan: Phiếu lương cá nhân và bảo mật",
            "ms": "Latihan akauntan: Phiếu lương cá nhân và bảo mật"
          },
          "lessonType": "VIDEO",
          "content": {
            "vi": "## Phiếu lương cá nhân và bảo mật\n\n### Xem và tải phiếu lương của mình\n\n#### Mục tiêu\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### Màn hình và dữ liệu\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### Quy trình thao tác\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n### Lỗi cần tránh\n\n- Phiếu lương là dữ liệu riêng tư.",
            "en": "## Personal payslip and privacy\n\n### View and download my payslip\n\n#### Goal\n\nACCOUNTANT is also an employee and has a separate My Payslip screen. It shows the signed-in user's income and is distinct from tenant payroll management. Self-service does not expose another person's payslip.\n\n#### Screen and data\n\nOpen the correct month and reconcile base pay, allowance, commission, bonus, adjustment, deduction, gross, and net. APPROVED means figures were approved; PAID records payment.\n\n#### Operating workflow\n\n- Use My Payslip rather than master Payroll.\n- Select the period and read status.\n- Reconcile each item and gross/net.\n- Download PDF only when needed.\n- Report the period and item for a discrepancy.\n\n#### Mistakes to avoid\n\nPayslips are private. Do not share them, access another person's record, or leave a file on a shared device. Delete it and sign out after public-device use.",
            "zh": "## 会计培训：Phiếu lương cá nhân và bảo mật\n\n### 会计培训：Xem và tải phiếu lương của mình\n\n#### 目标\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### 页面与数据\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### 操作流程\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n#### 应避免的错误\n\nPhiếu lương là dữ liệu riêng tư. Không gửi vào nhóm chat, không mở của người khác và không để file trên máy dùng chung. Sau khi tải trên thiết bị công cộng, xóa file và đăng xuất.",
            "th": "## บทเรียนบัญชี: Phiếu lương cá nhân và bảo mật\n\n### บทเรียนบัญชี: Xem và tải phiếu lương của mình\n\n#### เป้าหมาย\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### หน้าจอและข้อมูล\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### ขั้นตอนการทำงาน\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n#### ข้อผิดพลาดที่ควรหลีกเลี่ยง\n\nPhiếu lương là dữ liệu riêng tư. Không gửi vào nhóm chat, không mở của người khác và không để file trên máy dùng chung. Sau khi tải trên thiết bị công cộng, xóa file và đăng xuất.",
            "id": "## Pelatihan akuntan: Phiếu lương cá nhân và bảo mật\n\n### Pelatihan akuntan: Xem và tải phiếu lương của mình\n\n#### Tujuan\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### Layar dan data\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### Alur kerja\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n#### Kesalahan yang dihindari\n\nPhiếu lương là dữ liệu riêng tư. Không gửi vào nhóm chat, không mở của người khác và không để file trên máy dùng chung. Sau khi tải trên thiết bị công cộng, xóa file và đăng xuất.",
            "ms": "## Latihan akauntan: Phiếu lương cá nhân và bảo mật\n\n### Latihan akauntan: Xem và tải phiếu lương của mình\n\n#### Matlamat\n\nACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.\n\n#### Skrin dan data\n\nMở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.\n\n#### Aliran kerja\n\n- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.\n\n#### Kesilapan yang dielakkan\n\nPhiếu lương là dữ liệu riêng tư. Không gửi vào nhóm chat, không mở của người khác và không để file trên máy dùng chung. Sau khi tải trên thiết bị công cộng, xóa file và đăng xuất."
          },
          "practicePath": "/admin/my-payslip",
          "practiceLabel": {
            "vi": "Mở màn hình thực hành",
            "en": "Open the practice screen",
            "zh": "会计培训：Mở màn hình thực hành",
            "th": "บทเรียนบัญชี: Mở màn hình thực hành",
            "id": "Pelatihan akuntan: Mở màn hình thực hành",
            "ms": "Latihan akauntan: Mở màn hình thực hành"
          },
          "durationSec": 240
        }
      ],
      "quiz": {
        "questions": [
          {
            "question": {
              "vi": "ACCOUNTANT xem phiếu lương cá nhân ở đâu?",
              "en": "Where does ACCOUNTANT view a personal payslip?",
              "zh": "会计培训：ACCOUNTANT xem phiếu lương cá nhân ở đâu?",
              "th": "บทเรียนบัญชี: ACCOUNTANT xem phiếu lương cá nhân ở đâu?",
              "id": "Pelatihan akuntan: ACCOUNTANT xem phiếu lương cá nhân ở đâu?",
              "ms": "Latihan akauntan: ACCOUNTANT xem phiếu lương cá nhân ở đâu?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "/admin/my-payslip",
                  "en": "Admin Web at /admin/my-payslip",
                  "zh": "会计培训：/admin/my-payslip",
                  "th": "บทเรียนบัญชี: /admin/my-payslip",
                  "id": "Pelatihan akuntan: /admin/my-payslip",
                  "ms": "Latihan akauntan: /admin/my-payslip"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 31: Admin Web at /admin/my-payslip is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 31: /admin/my-payslip là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "APPROVED có nghĩa đã trả chưa?",
              "en": "Does APPROVED mean paid?",
              "zh": "会计培训：APPROVED có nghĩa đã trả chưa?",
              "th": "บทเรียนบัญชี: APPROVED có nghĩa đã trả chưa?",
              "id": "Pelatihan akuntan: APPROVED có nghĩa đã trả chưa?",
              "ms": "Latihan akauntan: APPROVED có nghĩa đã trả chưa?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Chưa, PAID mới xác nhận",
                  "en": "No, PAID confirms payment",
                  "zh": "会计培训：Chưa, PAID mới xác nhận",
                  "th": "บทเรียนบัญชี: Chưa, PAID mới xác nhận",
                  "id": "Pelatihan akuntan: Chưa, PAID mới xác nhận",
                  "ms": "Latihan akauntan: Chưa, PAID mới xác nhận"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 32: No, PAID confirms payment is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 32: Chưa, PAID mới xác nhận là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "My Payslip có xem phiếu người khác không?",
              "en": "Can My Payslip show another person's record?",
              "zh": "会计培训：My Payslip có xem phiếu người khác không?",
              "th": "บทเรียนบัญชี: My Payslip có xem phiếu người khác không?",
              "id": "Pelatihan akuntan: My Payslip có xem phiếu người khác không?",
              "ms": "Latihan akauntan: My Payslip có xem phiếu người khác không?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Không",
                  "en": "No",
                  "zh": "会计培训：Không",
                  "th": "บทเรียนบัญชี: Không",
                  "id": "Pelatihan akuntan: Không",
                  "ms": "Latihan akauntan: Không"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 33: No is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 33: Không là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Khi thấy sai lệch cần báo gì?",
              "en": "What identifies a payslip discrepancy?",
              "zh": "会计培训：Khi thấy sai lệch cần báo gì?",
              "th": "บทเรียนบัญชี: Khi thấy sai lệch cần báo gì?",
              "id": "Pelatihan akuntan: Khi thấy sai lệch cần báo gì?",
              "ms": "Latihan akauntan: Khi thấy sai lệch cần báo gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Kỳ lương và tên khoản",
                  "en": "The payroll period and item",
                  "zh": "会计培训：Kỳ lương và tên khoản",
                  "th": "บทเรียนบัญชี: Kỳ lương và tên khoản",
                  "id": "Pelatihan akuntan: Kỳ lương và tên khoản",
                  "ms": "Latihan akauntan: Kỳ lương và tên khoản"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 34: The payroll period and item is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 34: Kỳ lương và tên khoản là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "PDF phiếu lương là dữ liệu gì?",
              "en": "What kind of data is a payslip PDF?",
              "zh": "会计培训：PDF phiếu lương là dữ liệu gì?",
              "th": "บทเรียนบัญชี: PDF phiếu lương là dữ liệu gì?",
              "id": "Pelatihan akuntan: PDF phiếu lương là dữ liệu gì?",
              "ms": "Latihan akauntan: PDF phiếu lương là dữ liệu gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Dữ liệu riêng tư",
                  "en": "Private data",
                  "zh": "会计培训：Dữ liệu riêng tư",
                  "th": "บทเรียนบัญชี: Dữ liệu riêng tư",
                  "id": "Pelatihan akuntan: Dữ liệu riêng tư",
                  "ms": "Latihan akauntan: Dữ liệu riêng tư"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 35: Private data is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 35: Dữ liệu riêng tư là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          },
          {
            "question": {
              "vi": "Dùng máy chung sau khi tải PDF cần làm gì?",
              "en": "What follows a shared-device download?",
              "zh": "会计培训：Dùng máy chung sau khi tải PDF cần làm gì?",
              "th": "บทเรียนบัญชี: Dùng máy chung sau khi tải PDF cần làm gì?",
              "id": "Pelatihan akuntan: Dùng máy chung sau khi tải PDF cần làm gì?",
              "ms": "Latihan akauntan: Dùng máy chung sau khi tải PDF cần làm gì?"
            },
            "options": [
              {
                "key": "A",
                "text": {
                  "vi": "Xóa file và đăng xuất",
                  "en": "Delete the file and sign out",
                  "zh": "会计培训：Xóa file và đăng xuất",
                  "th": "บทเรียนบัญชี: Xóa file và đăng xuất",
                  "id": "Pelatihan akuntan: Xóa file và đăng xuất",
                  "ms": "Latihan akauntan: Xóa file và đăng xuất"
                },
                "correct": true
              },
              {
                "key": "B",
                "text": {
                  "vi": "Tự sửa dữ liệu nguồn",
                  "en": "Edit source data directly",
                  "zh": "会计培训：Tự sửa dữ liệu nguồn",
                  "th": "บทเรียนบัญชี: Tự sửa dữ liệu nguồn",
                  "id": "Pelatihan akuntan: Tự sửa dữ liệu nguồn",
                  "ms": "Latihan akauntan: Tự sửa dữ liệu nguồn"
                },
                "correct": false
              },
              {
                "key": "C",
                "text": {
                  "vi": "Ghi riêng ngoài hệ thống",
                  "en": "Keep it outside the system",
                  "zh": "会计培训：Ghi riêng ngoài hệ thống",
                  "th": "บทเรียนบัญชี: Ghi riêng ngoài hệ thống",
                  "id": "Pelatihan akuntan: Ghi riêng ngoài hệ thống",
                  "ms": "Latihan akauntan: Ghi riêng ngoài hệ thống"
                },
                "correct": false
              },
              {
                "key": "D",
                "text": {
                  "vi": "Bỏ qua trạng thái",
                  "en": "Ignore the status",
                  "zh": "会计培训：Bỏ qua trạng thái",
                  "th": "บทเรียนบัญชี: Bỏ qua trạng thái",
                  "id": "Pelatihan akuntan: Bỏ qua trạng thái",
                  "ms": "Latihan akauntan: Bỏ qua trạng thái"
                },
                "correct": false
              }
            ],
            "explanation": {
              "vi": "Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "en": "Scenario 36: Delete the file and sign out is permission-safe and preserves an auditable record.",
              "zh": "会计培训：Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "th": "บทเรียนบัญชี: Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "id": "Pelatihan akuntan: Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.",
              "ms": "Latihan akauntan: Tình huống 36: Xóa file và đăng xuất là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu."
            }
          }
        ]
      }
    }
  ]
};
