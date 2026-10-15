# Phase 10F — replay và demo, không tuning

- [x] Backup dev/demo, fingerprint 32 bảng dev trước mọi ghi; xác minh DB demo/Redis14.
- [x] Cohort synthetic riêng: 24 user/4 nhóm, giữ A/B; reset đúng ownership có unit test (chưa runtime reset), temporal split strict.
- [x] Replay HTTP tại cùng boundary: 24 user/72 target, current và 2 baseline, bootstrap 1000; lift dương nhưng không suy diễn khách thật.
- [x] Phân tích pool A, chọn 3 qualifier rồi probe Chrome VIEW/CART/WISHLIST; cache/base giữ nguyên, không target vào top-12.
- [ ] PARTIAL/STOP: Màn1 ×3 HTTP đạt, intent chỉ một lượt; stock/PURCHASE chưa chạy; diversity chỉ một phép chuẩn bị.
- [x] Dump sau, 32 bảng dev không đổi, backend 348/frontend58/lint/build; báo cáo đủ DONE/PARTIAL/NOT DONE.
- [x] Tách 4 nhóm commit local (fixture; replay metrics; intent/diagnostic; docs), không push; dừng trước tuning.

Điểm dừng bắt buộc: không có target intent vào top-12 sau probe đủ điều kiện thì báo nguyên nhân và dừng runtime tiếp theo.
