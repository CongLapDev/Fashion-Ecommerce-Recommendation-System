"""Append the source-grounded chatbot interaction as an editable Draw.io page."""
from pathlib import Path
from xml.etree import ElementTree as E
import sys,re,json
sys.path.insert(0,str(Path(__file__).resolve().parent))
from build_behavior_drawio import Sequence,validate_model

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/behavior-20261109'
BACKUP=ROOT/'backups/chatbot-sequence-20261201'

def main():
    s=Sequence('s08-chatbot','Tư vấn mua sắm qua chatbot',[
        ('user','Người dùng\nGuest / Customer',True),('ui','Giao diện\nchatbot',False),
        ('chat','Xử lý tư vấn\ntrong hệ thống',False),('redis','Redis\nPhiên hội thoại',False),
        ('data','Truy xuất dữ liệu\nsản phẩm / kho / gợi ý',False),('ai','Gemini',False)])
    s.call('user','ui','Nhập nhu cầu hoặc điều chỉnh lựa chọn')
    s.call('ui','chat','Gửi nội dung, mã phiên và mã lượt tư vấn')
    s.call('chat','redis','Kiểm tra phiên, giới hạn và lượt trùng; lấy ngữ cảnh')
    s.call('redis','chat','Ngữ cảnh và quyền xử lý lượt mới','reply')
    s.call('chat','ai','Cung cấp nhu cầu, ngữ cảnh và công cụ được phép')
    s.call('ai','chat','Nhu cầu đã phân tích và các điều kiện lựa chọn','reply')
    s.fragment('alt','Nhu cầu chưa rõ hoặc điều kiện mâu thuẫn')
    s.call('chat','chat','Chuẩn bị câu hỏi làm rõ hoặc yêu cầu điều chỉnh')
    s.branch('Đủ thông tin để tiếp tục tư vấn')
    s.fragment('opt','Nhánh khám phá phù hợp cần nguồn gợi ý')
    s.call('chat','data','Đọc nguồn gợi ý theo danh tính và ngữ cảnh')
    s.call('data','chat','Nguồn sản phẩm hỗ trợ lựa chọn','reply')
    s.end()
    s.fragment('loop','Khi cần gọi công cụ; trong giới hạn xử lý mỗi lượt')
    s.call('ai','chat','Yêu cầu công cụ tra cứu sản phẩm hoặc chi tiết','reply')
    s.call('chat','data','Kiểm tra và thực hiện yêu cầu tra cứu được phép')
    s.call('data','chat','Sản phẩm, biến thể, giá và khả năng mua','reply')
    s.call('chat','ai','Cung cấp kết quả tra cứu và các ràng buộc')
    s.end()
    s.call('ai','chat','Phản hồi tư vấn và lựa chọn sản phẩm nếu có','reply')
    s.call('chat','chat','Kiểm tra thông tin sản phẩm, điều kiện và căn cứ dữ liệu')
    s.fragment('opt','Kết quả chưa hợp lệ và còn lượt hiệu chỉnh')
    s.call('chat','ai','Gửi lỗi kiểm tra và dữ liệu để hiệu chỉnh')
    s.call('ai','chat','Kết quả đã hiệu chỉnh','reply')
    s.call('chat','chat','Kiểm tra lại; chọn phản hồi phù hợp hoặc báo lỗi')
    s.end();s.end()
    s.fragment('alt','Có phản hồi hợp lệ và việc lưu phiên thực hiện thành công')
    s.call('chat','redis','Lưu kết quả lượt và ngữ cảnh phiên một cách thống nhất')
    s.call('redis','chat','Xác nhận lưu thành công; giải phóng quyền xử lý','reply')
    s.call('chat','ui','Gửi kết quả cuối cùng và thông báo hoàn tất','reply')
    s.call('ui','user','Hiển thị trả lời, câu hỏi làm rõ hoặc sản phẩm đề xuất','reply')
    s.branch('Lỗi AI, dữ liệu, lưu phiên hoặc quá thời gian xử lý')
    s.call('chat','redis','Ghi nhận lượt thất bại và giải phóng quyền xử lý nếu có thể')
    s.call('chat','ui','Trả thông báo lỗi; không báo tư vấn thành công','reply')
    s.call('ui','user','Thông báo chưa thể xử lý và cho phép thử lại','reply')
    s.end()
    s.ref('Thông báo tiến độ SSE có thể phát trong khi xử lý; phản hồi cuối chỉ gửi sau khi lưu phiên thành công. Yêu cầu trùng được kiểm tra để tránh gọi AI lặp không cần thiết.')
    s.ref('Thành phần dữ liệu đại diện cho các giao diện đọc nghiệp vụ; Gemini không trực tiếp truy cập CSDL. Tư vấn không tạo đơn, thanh toán hoặc giữ tồn kho.')
    s.finish()
    # Preserve standard sequence notation while tightening vertical spacing.
    # Header/participant geometry is left intact; message spacing remains readable.
    result=validate_model(s)
    pg=s.xml().find('diagram');wrapper=E.Element('mxfile',host='app.diagrams.net',type='device');wrapper.append(pg)
    single=OUT/'2.2.6-trinh-tu-chatbot.drawio';assert not single.exists()
    combined=OUT/'2.2.6-bieu-do-trinh-tu.drawio';raw=combined.read_bytes();assert b'id="s08-chatbot"' not in raw
    revised=raw.replace(b'</mxfile>',E.tostring(pg,encoding='utf-8')+b'</mxfile>');E.fromstring(revised)
    for old in re.findall(rb'<diagram\b.*?</diagram>',raw,re.S):assert old in revised
    BACKUP.mkdir(parents=True,exist_ok=True);assert not (BACKUP/combined.name).exists()
    (BACKUP/combined.name).write_bytes(raw)
    single.write_bytes(E.tostring(wrapper,encoding='utf-8',xml_declaration=True));combined.write_bytes(revised)
    (BACKUP/'review.svg').write_bytes(E.tostring(s.svg(),encoding='utf-8'))
    (BACKUP/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))

if __name__=='__main__':main()
