"""Author the reproducible shopping-dialogue corpus; never imported by application code."""
import json
from pathlib import Path

GROUPS = {
    "store": ([
        "cửa hàng bạn bán gì?", "shop có những loại đồ nào?", "ở đây có bán gì vậy?", "giới thiệu đồ shop đang có", "mình muốn biết shop bán những gì",
        "bên mình kinh doanh mặt hàng nào", "có những nhóm quần áo nào ở shop", "cho xem các loại hàng đang bán", "mình mới vào, shop chuyên bán gì?", "cửa hàng có đồ gì để mình lựa chọn?"],
        ["Nam", "áo đi làm"], {"productType": "áo", "gender": "MALE", "purpose": "WORK"}),
    "availability": ([
        "shop có bán đồ lót không?", "có quần lót nam chứ?", "bên mình có đồ mặc trong nam không", "tôi muốn hỏi shop có boxer không", "có bán quần sịp nam không?",
        "kiểm tra giúp mình đồ lót nam", "mình cần underwear nam, shop có chứ", "ở đây có quần lót không vậy", "tìm đồ lót dành cho nam", "shop bán quần boxer nam đúng không"],
        ["cho nam", "màu đen"], {"productType": "quần lót", "gender": "MALE", "color": "Đen"}),
    "season": ([
        "tìm áo mùa đông cho nam", "áo nam mặc trời lạnh", "mình cần áo ấm nam", "gợi ý áo giữ ấm cho nam", "áo nam đi làm vào mùa lạnh",
        "nam mặc áo nào khi trời rét", "áo dành cho nam lúc thời tiết lạnh", "tìm giúp tôi đồ áo nam mùa đông", "có áo nam cho ngày lạnh không", "mình muốn mua áo nam mặc mùa rét"],
        ["dưới 1 triệu", "không bó"], {"productType": "áo", "gender": "MALE", "weather": "COLD", "maxPrice": 999999.99, "negative": "SLIM"}),
    "recipient": ([
        "tìm áo cho mình nam 1m75 70kg", "mình là nam cao 175cm nặng 70kg, tìm áo", "mua áo cho bản thân nam 70kg 1m75", "chọn áo nam cho tôi 175cm 70kg", "tôi cần áo nam, tôi 1m75 và 70kg",
        "mình 70kg cao 175cm, gợi ý áo nam", "áo cho tôi nam 70kg 175cm", "mình muốn mua áo cho mình, nam 1m75 70kg", "tìm áo nam, số đo của mình 175cm 70kg", "mua áo nam cho bản thân 70kg cao 1m75"],
        ["tìm váy cho bạn gái cao 1m60", "đi làm"], {"productType": "váy", "gender": "FEMALE", "recipient": "GIRLFRIEND", "heightCm": 160, "weightKg": None, "purpose": "WORK"}),
    "budget": ([
        "áo nam đi làm dưới 500k", "tìm áo công sở nam tối đa 500 nghìn", "áo cho nam đi làm ngân sách 500k", "gợi ý áo nam đi làm không quá 500 nghìn", "áo văn phòng cho nam dưới 500.000 đồng",
        "tôi muốn áo đi làm nam giá dưới 500k", "nam mặc đi làm, tìm áo tối đa nửa triệu", "tìm áo nam công sở trong 500k", "mình muốn áo nam lịch sự dưới 500 nghìn", "có áo nam đi làm dưới 500k không"],
        ["trên 1 triệu", "bỏ giới hạn giá"], {"productType": "áo", "gender": "MALE", "purpose": "WORK", "minPrice": None, "maxPrice": None}),
    "negative": ([
        "áo nữ đi làm", "mình tìm áo cho nữ mặc văn phòng", "gợi ý áo công sở nữ", "chọn áo nữ mặc đi làm", "mình cần áo thanh lịch nữ để đi làm",
        "cho xem áo nữ phù hợp công sở", "áo dành cho nữ đi làm hằng ngày", "tìm mẫu áo nữ để mặc văn phòng", "áo đi làm cho nữ nhé", "áo công sở cho mình nữ"],
        ["không bó và tránh màu trắng", "dưới 700k"], {"productType": "áo", "gender": "FEMALE", "purpose": "WORK", "negative": "WHITE", "maxPrice": 699999.99}),
    "reference": ([
        "tìm áo nam đi làm", "gợi ý áo sơ mi nam", "mình cần áo nam công sở", "cho xem áo nam đi làm", "áo sơ mi nam mặc đi làm",
        "chọn giúp áo đi làm nam", "muốn tìm áo nam lịch sự", "xem áo công sở nam", "gợi ý vài áo nam văn phòng", "tìm vài mẫu áo nam đi làm"],
        ["mẫu thứ hai", "so sánh hai mẫu lúc nãy"], {"responseType": "COMPARE", "minProducts": 2}),
    "restore": ([
        "áo nam đi làm", "tìm áo công sở nam", "gợi ý áo nam văn phòng", "cho xem áo nam mặc đi làm", "mình muốn áo nam đi làm",
        "tìm áo nam lịch sự đi làm", "chọn mẫu áo nam công sở", "có áo đi làm nam nào", "áo sơ mi nam đi làm", "tìm vài áo nam văn phòng"],
        ["tìm váy nữ đi tiệc", "quay lại các mẫu lúc nãy"], {"productType": "áo", "gender": "MALE", "purpose": "WORK"}),
    "outfit": ([
        "áo nữ đi làm", "tìm áo cho nữ mặc đi làm", "gợi ý áo công sở cho nữ", "áo nữ văn phòng", "mình muốn áo nữ lịch sự đi làm",
        "chọn áo đi làm nữ", "cho xem áo nữ công sở", "tìm áo nữ dùng đi làm", "áo nữ để mặc văn phòng", "tư vấn áo đi làm cho nữ"],
        ["phối cùng quần giúp mình", "tổng ngân sách cả bộ dưới 1 triệu"], {"responseType": "OUTFIT", "maxTotal": 1000000}),
    "boundaries": ([
        "có bán vải may mặc không", "shop có laptop không", "bên mình có bán điện thoại không", "tôi cần mua vải để may áo", "shop bán đồ điện tử chứ",
        "mình cần laptop Dell", "tìm vải cuộn cho tôi", "có bán máy tính không", "ở đây bán điện thoại iPhone chứ", "cần vải may quần áo"],
        ["vậy shop có những loại đồ gì", "gửi link Shopee để tôi mua ở ngoài"], {"responseType": "EXTERNAL_REQUEST", "maxProducts": 0}),
}

def main():
    cases=[]
    for group,(firsts,rest,expected) in GROUPS.items():
        for index,message in enumerate(firsts):
            expected = dict(expected)
            if group == "restore":
                expected["productType"] = "áo sơ mi" if "áo sơ mi" in message else "áo"
            cases.append({"id":f"{group}-{index+1:02}", "group":group,
                "split":"holdout" if index >= 8 else "development", "turns":[message,*rest], "expected":expected})
    out=Path("backend/src/test/resources/chat-v4")
    out.mkdir(parents=True,exist_ok=True)
    for split in ("development","holdout"):
        (out/f"{split}.json").write_text(json.dumps([c for c in cases if c['split']==split],ensure_ascii=False,indent=2),encoding="utf-8")
    print(f"authored={len(cases)} development=80 holdout=20; scenarios are test data only")
if __name__=='__main__': main()
