from __future__ import annotations

import copy
import io
import re
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET


W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
W = f"{{{W_NS}}}"
ET.register_namespace("w", W_NS)


def node_text(node: ET.Element) -> str:
    return "".join(text.text or "" for text in node.iter(f"{W}t"))


def replace_node_text(node: ET.Element, value: str) -> None:
    text_nodes = list(node.iter(f"{W}t"))
    if not text_nodes:
        paragraph = node.find(f".//{W}p")
        if paragraph is None:
            paragraph = ET.SubElement(node, f"{W}p")
        run = ET.SubElement(paragraph, f"{W}r")
        text_node = ET.SubElement(run, f"{W}t")
        text_nodes = [text_node]

    text_nodes[0].text = value
    if value.startswith(" ") or value.endswith(" "):
        text_nodes[0].set("{http://www.w3.org/XML/1998/namespace}space", "preserve")
    for text_node in text_nodes[1:]:
        text_node.text = ""


def find_paragraph(body: ET.Element, prefix: str) -> ET.Element:
    for paragraph in body.findall(f"{W}p"):
        if node_text(paragraph).strip().startswith(prefix):
            return paragraph
    raise ValueError(f"Không tìm thấy đoạn bắt đầu bằng: {prefix}")


def set_table_row(row: ET.Element, values: list[str]) -> None:
    cells = row.findall(f"{W}tc")
    if len(cells) != len(values):
        raise ValueError(f"Số ô không khớp: {len(cells)} != {len(values)}")
    for cell, value in zip(cells, values):
        replace_node_text(cell, value)


def build_document_xml(source_xml: bytes) -> bytes:
    namespaces: dict[str, str] = {}
    for _, namespace in ET.iterparse(io.BytesIO(source_xml), events=("start-ns",)):
        prefix, uri = namespace
        if prefix and prefix != "xml":
            namespaces[prefix] = uri
    for prefix, uri in namespaces.items():
        ET.register_namespace(prefix, uri)

    root = ET.fromstring(source_xml)
    body = root.find(f"{W}body")
    if body is None:
        raise ValueError("DOCX không có phần body")

    replace_node_text(
        find_paragraph(body, "ĐỢT 1"),
        "ĐỢT 1, NĂM HỌC 2026 – 2027",
    )
    replace_node_text(
        find_paragraph(body, "Tên đề tài"),
        "Tên đề tài: Xây dựng nền tảng thương mại điện tử trên Web tích hợp cá nhân hóa người dùng và hệ thống gợi ý sản phẩm",
    )
    replace_node_text(
        find_paragraph(body, "Thời gian thực hiện"),
        "Thời gian thực hiện: 15 tuần (105 ngày) - Từ …/…/2026 đến …/…/2027 (theo lịch giao đồ án của Khoa)",
    )
    replace_node_text(
        find_paragraph(body, "Hà Nội, ngày"),
        "Hà Nội, ngày … tháng … năm 2026",
    )

    tables = body.findall(f"{W}tbl")
    if len(tables) < 5:
        raise ValueError(f"Mẫu cần ít nhất 5 bảng, thực tế có {len(tables)}")

    student_row = tables[1].find(f"{W}tr")
    if student_row is None:
        raise ValueError("Không tìm thấy dòng thông tin sinh viên")
    set_table_row(
        student_row,
        [
            "Họ và tên sinh viên: Hoàng Công Lập",
            "Lớp: 22CN2",
            "Ngành: CNTT",
        ],
    )

    adviser_row = tables[2].find(f"{W}tr")
    if adviser_row is None:
        raise ValueError("Không tìm thấy dòng giảng viên hướng dẫn")
    set_table_row(
        adviser_row,
        ["Giảng viên hướng dẫn:", "........................................................"],
    )

    plan_table = tables[3]
    template_rows = plan_table.findall(f"{W}tr")
    if len(template_rows) < 2:
        raise ValueError("Bảng kế hoạch không có dòng dữ liệu mẫu")

    header = template_rows[0]
    row_template = template_rows[1]
    for row in list(plan_table.findall(f"{W}tr")):
        if row is not header:
            plan_table.remove(row)

    rows = [
        [
            "1",
            "Khảo sát bài toán thương mại điện tử thời trang; xác định mục tiêu, đối tượng sử dụng, phạm vi chức năng và tiêu chí đánh giá của đề tài.",
            "Tuần 1 (1 tuần)",
            "Hoàn thiện đề cương, phạm vi Must Have/Should Have, yêu cầu chức năng và phi chức năng; có bản nháp Chương 1.",
        ],
        [
            "2",
            "Nghiên cứu cơ sở lý thuyết và công nghệ: Java 21, Spring Boot, React + TypeScript + Vite, PostgreSQL, Redis, RabbitMQ, RESTful API, JWT/OAuth2 và thuật toán gợi ý tính điểm đa yếu tố. Phân tích use case, kiến trúc và dữ liệu.",
            "Tuần 2–3 (2 tuần)",
            "Hoàn thiện cơ sở lý thuyết, use case, kiến trúc Modular Monolith, ERD và thiết kế cơ sở dữ liệu; có bản nháp Chương 2–3.",
        ],
        [
            "3",
            "Thiết kế UI/UX theo bản sắc riêng: khảo sát có chọn lọc các website thời trang, xây dựng sitemap, user flow, design system, wireframe và prototype cho các màn hình trọng tâm; không sao chép nguyên mẫu giao diện. Xác định quy tắc responsive và accessibility.",
            "Tuần 4–5 (2 tuần)",
            "Có design system, bộ wireframe/prototype cho luồng mua hàng và quản trị, quy chuẩn màu sắc–kiểu chữ–component và phương án giao diện được thống nhất; làm dữ liệu cho Chương 4.",
        ],
        [
            "4",
            "Xây dựng hạ tầng và Backend nền tảng: Docker Compose, Flyway, PostgreSQL, Redis, RabbitMQ; phát triển các module User/Auth, Notification, Catalog và Inventory; xây dựng kiểm thử đơn vị và tích hợp cho các luồng chính.",
            "Tuần 6–8 (3 tuần)",
            "Các dịch vụ nền khởi động ổn định; xác thực/phân quyền, email, quản lý sản phẩm–biến thể–ảnh và tồn kho hoạt động qua API; migration và kiểm thử chính chạy đạt.",
        ],
        [
            "5",
            "Phát triển các chức năng thương mại và tích hợp Frontend: duyệt/tìm kiếm/lọc sản phẩm, giỏ hàng, wishlist, coupon, checkout, đơn hàng và thanh toán COD/ZaloPay Sandbox; hiện thực giao diện Customer/Admin theo thiết kế đã chốt.",
            "Tuần 9–10 (2 tuần)",
            "Hoàn thành luồng mua hàng end-to-end từ xem sản phẩm đến đặt hàng/thanh toán; giao diện responsive, có xử lý trạng thái loading, rỗng, lỗi và phân quyền.",
        ],
        [
            "6",
            "Xây dựng chức năng đánh giá, thu thập hành vi và hệ thống gợi ý sản phẩm cá nhân hóa bằng Weighted Multi-Factor Scoring; bổ sung cache Redis, fallback cho người dùng mới, quản trị người dùng và dashboard thống kê.",
            "Tuần 11–12 (2 tuần)",
            "Hệ thống tạo được gợi ý cá nhân hóa/sản phẩm tương tự, có cơ chế fallback và dữ liệu demo; hoàn thiện review, quản trị và các chỉ số dashboard theo phạm vi.",
        ],
        [
            "7",
            "Tích hợp, kiểm thử và đánh giá toàn hệ thống; rà soát bảo mật, hiệu năng, tính đúng đắn giao dịch, responsive/accessibility; sửa lỗi, tối ưu và triển khai môi trường demo bằng Docker.",
            "Tuần 13–14 (2 tuần)",
            "Có bộ test case và kết quả kiểm thử; các luồng nghiệp vụ chính chạy ổn định, lỗi quan trọng được khắc phục; có bản triển khai demo và số liệu đánh giá cho Chương 6.",
        ],
        [
            "8",
            "Hoàn thiện báo cáo đồ án, chuẩn hóa hình vẽ/bảng biểu/tài liệu tham khảo; biên tập nội dung, chuẩn bị slide, kịch bản demo và luyện tập bảo vệ.",
            "Tuần 15 (1 tuần)",
            "Báo cáo hoàn chỉnh dự kiến khoảng 80 trang nội dung chính (không tính phụ lục), mã nguồn và hướng dẫn triển khai, slide thuyết trình và kịch bản demo.",
        ],
    ]

    para_id_attr = "{http://schemas.microsoft.com/office/word/2010/wordml}paraId"
    for row_number, values in enumerate(rows, start=1):
        row = copy.deepcopy(row_template)
        for paragraph_number, paragraph in enumerate(row.iter(f"{W}p",), start=1):
            paragraph.set(para_id_attr, f"{row_number:04X}{paragraph_number:04X}")
        set_table_row(row, values)
        plan_table.append(row)

    generated_xml = ET.tostring(root, encoding="utf-8", xml_declaration=True)
    source_open = re.search(rb"<w:document\b.*?>", source_xml, flags=re.DOTALL)
    generated_open = re.search(rb"<w:document\b.*?>", generated_xml, flags=re.DOTALL)
    if source_open is None or generated_open is None:
        raise ValueError("Không thể bảo toàn khai báo namespace của tài liệu Word")
    generated_tag = generated_open.group(0)
    for declaration in re.findall(rb'\s+xmlns:[A-Za-z_][\w.-]*="[^"]+"', source_open.group(0)):
        prefix = declaration.split(b"=", 1)[0].strip()
        if prefix + b"=" not in generated_tag:
            generated_tag = generated_tag[:-1] + declaration + b">"

    return source_xml[: source_open.start()] + generated_tag + generated_xml[generated_open.end() :]


def generate(template_path: Path, output_path: Path) -> None:
    output_path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(template_path, "r") as source:
        document_xml = build_document_xml(source.read("word/document.xml"))
        with zipfile.ZipFile(output_path, "w", zipfile.ZIP_DEFLATED) as target:
            for item in source.infolist():
                data = document_xml if item.filename == "word/document.xml" else source.read(item.filename)
                target.writestr(item, data)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("Cách dùng: python generate_graduation_plan.py <file-mau.docx> <file-dau-ra.docx>")
    generate(Path(sys.argv[1]), Path(sys.argv[2]))
