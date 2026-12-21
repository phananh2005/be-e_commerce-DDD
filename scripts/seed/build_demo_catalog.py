"""
Build src/main/resources/seed/demo-catalog.json for the demo seeder.

- Keeps the curated tech products already in the catalog (Vietnamese names, variants).
- Adds non-tech products from a dummyjson.com dump (images hosted on cdn.dummyjson.com),
  with Vietnamese names, categories and variants.
- Adds 2 sibling editions per base product (limited edition, combo, gift set, ...), each with
  its own price, stock and description; the thumbnail rotates through the base gallery.
- Writes long Vietnamese descriptions (intro, highlights, specs, usage, policies) with
  embedded images, using a small Markdown subset rendered by the FE:
      ## Heading      - bullet      ![alt](https://...)      plain paragraph

Usage (one-off, from the repo root):
    curl -s "https://dummyjson.com/products?limit=0" -o /path/to/dummyjson-products.json
    python -I scripts/seed/build_demo_catalog.py /path/to/dummyjson-products.json

Deterministic: running it again produces the same file. Products already in the catalog
are matched by name, so they are not duplicated.
"""
import hashlib
import json
import math
import random
import sys
from pathlib import Path

CATALOG = Path(__file__).resolve().parents[2] / "src/main/resources/seed/demo-catalog.json"
USD_TO_VND = 25_000

# ── Categories ────────────────────────────────────────────────────────────────

DUMMY_TO_CATEGORY = {
    "beauty": "Làm đẹp",
    "skin-care": "Làm đẹp",
    "fragrances": "Nước hoa",
    "furniture": "Nội thất",
    "home-decoration": "Trang trí nhà cửa",
    "kitchen-accessories": "Đồ dùng nhà bếp",
    "groceries": "Bách hóa",
    "mens-shirts": "Thời trang nam",
    "tops": "Thời trang nữ",
    "womens-dresses": "Thời trang nữ",
    "mens-shoes": "Giày dép",
    "womens-shoes": "Giày dép",
    "womens-bags": "Túi xách",
    "womens-jewellery": "Trang sức",
    "sunglasses": "Kính mắt",
    "mens-watches": "Đồng hồ thời trang",
    "womens-watches": "Đồng hồ thời trang",
    "sports-accessories": "Thể thao",
}

NEW_CATEGORIES = {
    "Làm đẹp": "Mỹ phẩm trang điểm và sản phẩm chăm sóc da, chăm sóc cơ thể chính hãng.",
    "Nước hoa": "Nước hoa nam, nữ và unisex từ các nhà mốt danh tiếng.",
    "Nội thất": "Giường, sofa, bàn ghế và nội thất phòng tắm cho không gian sống tiện nghi.",
    "Trang trí nhà cửa": "Đèn, chậu cây, khung ảnh và đồ trang trí giúp ngôi nhà thêm ấm cúng.",
    "Đồ dùng nhà bếp": "Dụng cụ nấu nướng, đồ gia dụng và phụ kiện nhà bếp bền đẹp.",
    "Bách hóa": "Thực phẩm tươi, đồ uống và nhu yếu phẩm giao nhanh mỗi ngày.",
    "Thời trang nam": "Áo sơ mi, áo thun nam trẻ trung, dễ phối đồ.",
    "Thời trang nữ": "Váy, đầm và áo nữ thanh lịch cho đi làm, đi chơi, dự tiệc.",
    "Giày dép": "Giày thể thao, giày cao gót và dép thời trang cho nam và nữ.",
    "Túi xách": "Túi xách tay, túi da và balo thời trang cho phái nữ.",
    "Trang sức": "Bông tai, phụ kiện trang sức điểm nhấn cho mọi trang phục.",
    "Kính mắt": "Kính râm thời trang chống tia UV, bảo vệ mắt khi ra ngoài.",
    "Đồng hồ thời trang": "Đồng hồ cơ, đồng hồ thời trang nam nữ từ phổ thông đến cao cấp.",
    "Thể thao": "Bóng, vợt, găng tay và dụng cụ cho các môn thể thao phổ biến.",
}

# ── New products: dummyjson id -> (Vietnamese name, short intro, optional variant spec) ──
# variant spec: (attribute, [values], [price multipliers]) ; omitted -> category default.

P = {
    # Làm đẹp
    1: ("Mascara Essence Lash Princess", "Mascara làm dày và dài mi, công thức lâu trôi, không thử nghiệm trên động vật.", None),
    2: ("Bảng phấn mắt kèm gương", "Bảng phấn mắt nhiều tông màu từ trung tính đến nổi bật, có gương tiện dặm lại khi ra ngoài.", None),
    3: ("Phấn phủ dạng hộp Velvet Touch", "Phấn phủ mịn giúp kiềm dầu, cố định lớp nền và cho làn da mờ lì tự nhiên.", None),
    4: ("Son thỏi màu đỏ Chic Cosmetics", "Son thỏi đỏ cổ điển, lên màu chuẩn chỉ sau một lần lướt, giữ màu nhiều giờ.", ("Màu sắc", ["Đỏ cổ điển", "Đỏ cam", "Đỏ rượu"], [1, 1, 1])),
    5: ("Sơn móng tay màu đỏ Nail Couture", "Sơn móng bóng đẹp, nhanh khô, bền màu đến một tuần.", ("Màu sắc", ["Đỏ", "Hồng đất", "Nude"], [1, 1, 1])),
    118: ("Nước rửa tay Attitude Super Leaves", "Nước rửa tay chiết xuất thực vật, dịu nhẹ với da tay, không chứa hương liệu tổng hợp.", ("Dung tích", ["473ml", "Combo 2 chai"], [1, 1.85])),
    119: ("Sữa tắm Olay Ultra Moisture bơ hạt mỡ", "Sữa tắm dưỡng ẩm sâu với bơ hạt mỡ, giữ da mềm mịn sau khi tắm.", ("Dung tích", ["500ml", "1 lít"], [1, 1.7])),
    120: ("Sữa dưỡng thể và mặt Vaseline Men", "Kem dưỡng cho nam thấm nhanh, không bết dính, dùng được cho cả mặt và cơ thể.", ("Dung tích", ["200ml", "400ml"], [1, 1.75])),
    # Nước hoa
    6: ("Nước hoa Calvin Klein CK One", "Hương unisex tươi mát, sạch sẽ, phù hợp dùng hằng ngày cho cả nam và nữ.", None),
    7: ("Nước hoa Chanel Coco Noir EDP", "Hương thơm bí ẩn, quyến rũ với hoa hồng, hoắc hương và trầm hương.", None),
    8: ("Nước hoa Dior J'adore", "Bó hoa sang trọng của hoa nhài, hoa hồng và ngọc lan tây dành cho phái nữ.", None),
    9: ("Nước hoa Dolce & Gabbana Dolce Shine EDP", "Hương trái cây ngọt ngào, rạng rỡ với xoài, hoa nhài và gỗ vàng.", None),
    10: ("Nước hoa Gucci Bloom EDP", "Hương hoa trắng nồng nàn, nữ tính lấy cảm hứng từ một khu vườn đang nở rộ.", None),
    # Nội thất
    11: ("Giường ngủ Annibale Colombo", "Giường ngủ cao cấp bọc nệm, khung gỗ chắc chắn, mang phong cách cổ điển Ý.", ("Kích thước", ["1m6 x 2m", "1m8 x 2m"], [1, 1.15])),
    12: ("Sofa Annibale Colombo", "Sofa bọc vải cao cấp, đệm ngồi êm ái, điểm nhấn sang trọng cho phòng khách.", ("Màu sắc", ["Kem", "Xám tro"], [1, 1])),
    13: ("Tủ đầu giường gỗ anh đào châu Phi", "Tủ đầu giường gỗ anh đào vân đẹp, ngăn kéo rộng để đồ cá nhân.", None),
    14: ("Ghế họp Knoll Saarinen Executive", "Ghế phòng họp thiết kế kinh điển, ngồi êm, phù hợp văn phòng hiện đại.", ("Màu sắc", ["Đen", "Be"], [1, 1])),
    15: ("Tủ lavabo gỗ kèm gương phòng tắm", "Bộ tủ lavabo gỗ kèm gương, tối ưu không gian lưu trữ cho phòng tắm.", None),
    # Bách hóa
    16: ("Táo đỏ nhập khẩu", "Táo đỏ giòn ngọt, mọng nước, được tuyển chọn và bảo quản lạnh.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    17: ("Thịt bò bít tết", "Thăn bò cắt miếng dày vừa, mềm, thích hợp áp chảo hoặc nướng.", ("Khối lượng", ["250g", "500g"], [1, 1.9])),
    18: ("Thức ăn hạt cho mèo", "Hạt dinh dưỡng cho mèo trưởng thành, bổ sung taurine tốt cho mắt và tim.", ("Khối lượng", ["400g", "1.5kg"], [1, 3.2])),
    19: ("Thịt gà tươi", "Thịt gà ta tươi, săn chắc, sơ chế sạch, đóng khay tiện lợi.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    20: ("Dầu ăn thực vật", "Dầu ăn tinh luyện, không cholesterol, dùng chiên xào hằng ngày.", ("Dung tích", ["1 lít", "2 lít"], [1, 1.9])),
    21: ("Dưa leo", "Dưa leo tươi giòn, phù hợp ăn sống, làm salad hoặc nước ép.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    22: ("Thức ăn hạt cho chó", "Hạt dinh dưỡng cho chó trưởng thành, giúp lông mượt và hệ tiêu hóa khỏe.", ("Khối lượng", ["400g", "1.5kg"], [1, 3.2])),
    23: ("Trứng gà", "Trứng gà tươi, lòng đỏ đậm, được kiểm tra và làm sạch vỏ.", ("Quy cách", ["Hộp 10 quả", "Hộp 30 quả"], [1, 2.8])),
    24: ("Cá phi lê cắt khúc", "Cá phi lê tươi, đã làm sạch xương, tiện chế biến món chiên, kho, hấp.", ("Khối lượng", ["300g", "500g"], [1, 1.6])),
    25: ("Ớt chuông xanh", "Ớt chuông xanh giòn, vị thanh, dùng xào hoặc làm salad.", ("Khối lượng", ["300g", "500g"], [1, 1.6])),
    26: ("Ớt xanh", "Ớt xanh cay nồng, tươi mới mỗi ngày, dùng làm gia vị.", ("Khối lượng", ["100g", "250g"], [1, 2.3])),
    27: ("Mật ong nguyên chất", "Mật ong thiên nhiên sánh đặc, thơm dịu, dùng pha nước hoặc làm bánh.", ("Dung tích", ["250ml", "500ml"], [1, 1.85])),
    28: ("Kem lạnh hộp", "Kem hộp nhiều vị béo mịn, mát lạnh cho cả gia đình.", ("Hương vị", ["Vani", "Socola", "Dâu"], [1, 1, 1])),
    29: ("Nước ép trái cây", "Nước ép trái cây nguyên chất, không thêm đường, giàu vitamin.", ("Quy cách", ["Chai 1 lít", "Lốc 4 chai"], [1, 3.7])),
    30: ("Kiwi xanh", "Kiwi xanh chua ngọt, giàu vitamin C và chất xơ.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    31: ("Chanh vàng", "Chanh vàng mọng nước, thơm tinh dầu, dùng pha đồ uống và nấu ăn.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    32: ("Sữa tươi tiệt trùng", "Sữa tươi tiệt trùng ít đường, bổ sung canxi cho cả gia đình.", ("Quy cách", ["Hộp 1 lít", "Thùng 12 hộp"], [1, 11])),
    33: ("Dâu tằm", "Dâu tằm chín mọng, vị chua ngọt, dùng ăn tươi hoặc ngâm siro.", ("Khối lượng", ["250g", "500g"], [1, 1.9])),
    34: ("Cà phê Nescafé", "Cà phê hòa tan thơm đậm, pha nhanh cho buổi sáng tỉnh táo.", ("Quy cách", ["Hũ 200g", "Hũ 400g"], [1, 1.85])),
    35: ("Khoai tây", "Khoai tây ruột vàng bở, thích hợp chiên, nướng, nấu súp.", ("Khối lượng", ["1kg", "2kg"], [1, 1.9])),
    36: ("Bột protein whey", "Bột protein hỗ trợ phục hồi cơ bắp sau tập luyện, dễ hòa tan.", ("Khối lượng", ["1kg", "2kg"], [1, 1.85])),
    37: ("Hành tím", "Hành tím củ chắc, thơm, dùng phi hành và nêm nếm món ăn.", ("Khối lượng", ["500g", "1kg"], [1, 1.9])),
    38: ("Gạo thơm", "Gạo thơm hạt dài, cơm dẻo mềm, giữ được hương thơm khi nguội.", ("Khối lượng", ["5kg", "10kg"], [1, 1.95])),
    39: ("Nước ngọt có ga", "Nước ngọt có ga mát lạnh, giải khát tức thì.", ("Quy cách", ["Lon 330ml", "Thùng 24 lon"], [1, 22])),
    40: ("Dâu tây", "Dâu tây đỏ mọng, thơm ngọt, đóng hộp cẩn thận tránh dập.", ("Khối lượng", ["250g", "500g"], [1, 1.9])),
    41: ("Khăn giấy hộp", "Khăn giấy rút mềm mại, dai, không bụi giấy.", ("Quy cách", ["Hộp lẻ", "Lốc 5 hộp"], [1, 4.6])),
    42: ("Nước suối đóng chai", "Nước uống tinh khiết đóng chai, tiện mang theo mọi lúc.", ("Quy cách", ["Chai 500ml", "Thùng 24 chai"], [1, 21])),
    # Trang trí nhà cửa
    43: ("Xích đu trang trí", "Xích đu mây trang trí ban công, sân vườn, tạo góc thư giãn thoải mái.", None),
    44: ("Khung ảnh cây gia đình", "Khung ảnh nhiều ô hình cây gia phả, lưu giữ khoảnh khắc của cả nhà.", None),
    45: ("Chậu cây cảnh trang trí", "Cây xanh giả trang trí kèm chậu, không cần chăm sóc mà vẫn tươi tắn.", None),
    46: ("Chậu trồng cây", "Chậu trồng cây kiểu dáng tối giản, phù hợp cây để bàn và cây nội thất.", ("Kích thước", ["Nhỏ", "Vừa", "Lớn"], [1, 1.4, 1.9])),
    47: ("Đèn bàn", "Đèn bàn ánh sáng dịu, chụp vải, phù hợp đọc sách và trang trí phòng ngủ.", ("Màu sắc", ["Trắng", "Đen"], [1, 1])),
    # Đồ dùng nhà bếp
    48: ("Sạn tre", "Sạn tre tự nhiên, không làm trầy chảo chống dính.", None),
    49: ("Cốc nhôm đen", "Cốc nhôm nhẹ, bền, giữ nhiệt tốt, phù hợp dã ngoại.", None),
    50: ("Phới lồng đánh trứng", "Phới lồng inox đánh trứng, đánh kem nhanh và đều tay.", None),
    51: ("Máy xay sinh tố", "Máy xay sinh tố công suất mạnh, cối lớn, xay nhuyễn đá và trái cây.", None),
    52: ("Chảo xào thép carbon", "Chảo thép carbon lòng sâu, truyền nhiệt nhanh, xào nấu đậm vị.", ("Kích thước", ["28cm", "32cm"], [1, 1.25])),
    53: ("Thớt gỗ", "Thớt gỗ nguyên khối dày dặn, hạn chế trầy xước và ẩm mốc.", None),
    54: ("Dụng cụ vắt cam màu vàng", "Dụng cụ vắt cam chanh nhỏ gọn, lấy tối đa nước cốt.", None),
    55: ("Dụng cụ cắt trứng", "Dụng cụ cắt trứng luộc thành lát đều, trình bày món ăn đẹp mắt.", None),
    56: ("Bếp điện đơn", "Bếp điện nấu nhanh, điều chỉnh nhiệt độ linh hoạt, dễ vệ sinh.", None),
    57: ("Rây lọc lưới mịn", "Rây inox lưới mịn để lọc bột, lọc nước dùng và trà.", None),
    58: ("Bộ nĩa inox", "Nĩa inox sáng bóng, không gỉ, an toàn khi dùng hằng ngày.", ("Quy cách", ["Bộ 6 chiếc", "Bộ 12 chiếc"], [1, 1.85])),
    59: ("Ly thủy tinh", "Ly thủy tinh trong suốt, dày dặn, dùng uống nước và nước ép.", ("Quy cách", ["Bộ 6 ly", "Bộ 12 ly"], [1, 1.85])),
    60: ("Dụng cụ bào sợi màu đen", "Dụng cụ bào rau củ, phô mai nhiều mặt cắt tiện dụng.", None),
    61: ("Máy xay cầm tay", "Máy xay cầm tay đa năng, xay súp, sinh tố và đánh trứng.", None),
    62: ("Khay làm đá", "Khay làm đá silicone mềm, lấy đá dễ dàng, có nắp đậy.", None),
    63: ("Rây bột nhà bếp", "Rây bột inox tay cầm chắc chắn, dùng làm bánh và lọc thực phẩm.", None),
    64: ("Dao bếp", "Dao bếp thép không gỉ sắc bén, cán cầm chống trượt.", None),
    65: ("Hộp cơm giữ nhiệt", "Hộp cơm nhiều ngăn, kín khí, mang theo đi làm và đi học.", None),
    66: ("Lò vi sóng", "Lò vi sóng hâm nóng, rã đông nhanh, bảng điều khiển dễ dùng.", None),
    67: ("Giá treo cốc", "Giá treo cốc gọn gàng, giúp cốc nhanh khô và tiết kiệm diện tích.", None),
    68: ("Chảo chống dính", "Chảo chống dính đáy từ, dùng được trên mọi loại bếp.", ("Kích thước", ["24cm", "28cm"], [1, 1.2])),
    69: ("Đĩa sứ", "Đĩa sứ trắng men bóng, dùng được trong lò vi sóng.", ("Quy cách", ["Bộ 4 đĩa", "Bộ 8 đĩa"], [1, 1.85])),
    70: ("Kẹp gắp thức ăn màu đỏ", "Kẹp gắp đầu silicone chịu nhiệt, gắp nướng và trộn salad.", None),
    71: ("Nồi inox nắp kính", "Nồi inox nắp kính cường lực, quan sát món ăn khi nấu.", ("Kích thước", ["20cm", "24cm"], [1, 1.3])),
    72: ("Xẻng lật có rãnh", "Xẻng lật có rãnh thoát dầu, lật trứng và cá dễ dàng.", None),
    73: ("Kệ gia vị", "Kệ để gia vị nhiều tầng, sắp xếp lọ gia vị gọn gàng.", None),
    74: ("Bộ thìa inox", "Thìa inox cán dày, cầm chắc tay, sáng bóng bền lâu.", ("Quy cách", ["Bộ 6 chiếc", "Bộ 12 chiếc"], [1, 1.85])),
    75: ("Khay bưng đồ", "Khay bưng đồ chống trượt, dùng phục vụ trà và bữa sáng.", None),
    76: ("Cây cán bột gỗ", "Cây cán bột gỗ nhẵn mịn, cán bột làm bánh đều tay.", None),
    77: ("Dụng cụ gọt vỏ màu vàng", "Dụng cụ gọt vỏ lưỡi sắc, gọt rau củ nhanh và mỏng.", None),
    # Thời trang nam
    83: ("Áo sơ mi caro xanh đen", "Áo sơ mi caro phối xanh đen trẻ trung, chất cotton thoáng mát.", None),
    84: ("Áo thun nam Gigabyte Aorus", "Áo thun nam in logo Aorus, chất thun co giãn, phù hợp game thủ.", None),
    85: ("Áo sơ mi nam kẻ ô", "Áo sơ mi kẻ ô cổ điển, form vừa người, dễ phối quần jean và kaki.", None),
    86: ("Áo sơ mi nam ngắn tay", "Áo sơ mi ngắn tay thoải mái cho ngày hè, vải ít nhăn.", None),
    87: ("Áo sơ mi nam caro", "Áo sơ mi caro phong cách đường phố, mặc đi làm hay đi chơi đều hợp.", None),
    # Giày dép
    88: ("Giày Nike Air Jordan 1 đỏ đen", "Mẫu sneaker huyền thoại phối đỏ đen, cổ cao, đế êm.", None),
    89: ("Giày đinh bóng chày Nike", "Giày đinh bám sân tốt, hỗ trợ bứt tốc và đổi hướng.", None),
    90: ("Giày Puma Future Rider", "Giày chạy phong cách retro, đế đệm êm, nhẹ chân.", None),
    91: ("Giày thể thao Off White trắng đỏ", "Sneaker trắng phối đỏ nổi bật, phong cách streetwear.", None),
    92: ("Giày thể thao Off White đỏ", "Sneaker cổ thấp phối màu táo bạo, dễ phối đồ năng động.", None),
    185: ("Dép lê nữ đen nâu", "Dép lê đế mềm, êm chân, dùng đi trong nhà và dạo phố.", None),
    186: ("Giày cao gót Calvin Klein", "Giày cao gót thanh lịch, gót vững, phù hợp công sở và dự tiệc.", None),
    187: ("Giày nữ màu vàng ánh kim", "Giày nữ ánh kim lấp lánh, điểm nhấn cho trang phục dạ tiệc.", None),
    188: ("Giày nữ Pampi", "Giày nữ kiểu dáng nhẹ nhàng, đế bằng dễ di chuyển cả ngày.", None),
    189: ("Giày nữ màu đỏ", "Giày nữ màu đỏ nổi bật, chất liệu mềm, ôm chân.", None),
    # Đồng hồ thời trang
    93: ("Đồng hồ nam dây da nâu", "Đồng hồ nam dây da nâu lịch lãm, mặt số dễ đọc.", None),
    94: ("Đồng hồ Longines Master Collection", "Đồng hồ cơ Thụy Sĩ cổ điển, vỏ thép, mặt số tinh xảo.", None),
    95: ("Đồng hồ Rolex Cellini Date mặt đen", "Đồng hồ Rolex Cellini mặt đen tối giản, sang trọng.", None),
    96: ("Đồng hồ Rolex Cellini Moonphase", "Rolex Cellini với tính năng lịch tuần trăng độc đáo.", None),
    97: ("Đồng hồ Rolex Datejust", "Mẫu Rolex Datejust biểu tượng với cửa sổ lịch ngày.", None),
    98: ("Đồng hồ Rolex Submariner", "Đồng hồ lặn Rolex Submariner bền bỉ, chống nước tốt.", None),
    190: ("Đồng hồ IWC Ingenieur Automatic", "Đồng hồ cơ tự động IWC vỏ thép, thiết kế kỹ thuật mạnh mẽ.", None),
    191: ("Đồng hồ nữ Rolex Cellini Moonphase", "Phiên bản nữ của Rolex Cellini Moonphase thanh lịch.", None),
    192: ("Đồng hồ nữ Rolex Datejust", "Rolex Datejust nữ tinh tế, phù hợp mọi dịp quan trọng.", None),
    193: ("Đồng hồ nữ mạ vàng", "Đồng hồ nữ mạ vàng sang trọng, dây kim loại mảnh.", None),
    194: ("Đồng hồ đeo tay nữ", "Đồng hồ nữ mặt tròn nhỏ xinh, dây đeo thoải mái.", None),
    # Thể thao
    137: ("Bóng bầu dục", "Bóng bầu dục da tổng hợp, bám tay, phù hợp tập luyện.", None),
    138: ("Bóng chày", "Bóng chày khâu tay tiêu chuẩn, dùng tập và thi đấu phong trào.", ("Quy cách", ["1 quả", "Hộp 6 quả"], [1, 5.4])),
    139: ("Găng tay bóng chày", "Găng tay bóng chày da mềm, bắt bóng chắc tay.", None),
    140: ("Bóng rổ", "Bóng rổ da PU bám tay, nảy đều, dùng sân trong nhà và ngoài trời.", ("Kích cỡ", ["Size 6", "Size 7"], [1, 1.1])),
    141: ("Vành rổ", "Vành rổ thép kèm lưới, lắp đặt dễ dàng tại nhà.", None),
    142: ("Bóng cricket", "Bóng cricket da khâu chắc chắn, độ nảy ổn định.", None),
    143: ("Gậy cricket", "Gậy cricket gỗ liễu, cân bằng tốt khi đánh bóng.", None),
    144: ("Mũ bảo hiểm cricket", "Mũ bảo hiểm cricket có lưới bảo vệ mặt, lót êm.", None),
    145: ("Bộ cọc wicket cricket", "Bộ cọc wicket tiêu chuẩn cho sân tập cricket.", None),
    146: ("Quả cầu lông lông vũ", "Cầu lông lông vũ bay ổn định, phù hợp tập luyện và thi đấu.", ("Quy cách", ["Ống 12 quả", "Thùng 5 ống"], [1, 4.7])),
    147: ("Bóng đá", "Bóng đá size 5 khâu máy, phù hợp sân cỏ nhân tạo.", None),
    148: ("Bóng golf", "Bóng golf bay xa, kiểm soát tốt khi đánh.", ("Quy cách", ["Hộp 3 quả", "Hộp 12 quả"], [1, 3.6])),
    149: ("Gậy golf sắt", "Gậy golf sắt cán thép, đánh bóng chính xác.", None),
    150: ("Gậy bóng chày kim loại", "Gậy bóng chày hợp kim nhẹ, chắc chắn.", None),
    151: ("Bóng tennis", "Bóng tennis nảy tốt, bền với mặt sân cứng.", ("Quy cách", ["Ống 3 quả", "Thùng 4 ống"], [1, 3.8])),
    152: ("Vợt tennis", "Vợt tennis khung nhẹ, cân bằng giữa lực và kiểm soát.", None),
    153: ("Bóng chuyền", "Bóng chuyền da mềm, giảm đau tay khi đỡ bóng.", None),
    # Kính mắt
    154: ("Kính râm đen", "Kính râm gọng đen cá tính, tròng chống tia UV400.", None),
    155: ("Kính râm cổ điển", "Kính râm dáng cổ điển, hợp nhiều khuôn mặt.", None),
    156: ("Kính râm xanh đen", "Kính râm phối xanh đen thời trang, tròng phân cực.", None),
    157: ("Kính tiệc vui nhộn", "Kính kiểu dáng vui nhộn cho tiệc tùng và chụp ảnh.", None),
    158: ("Kính râm thời trang", "Kính râm thời trang gọng nhẹ, đeo lâu không đau tai.", None),
    # Thời trang nữ
    162: ("Đầm xanh dáng xòe", "Đầm xòe màu xanh nữ tính, chất vải nhẹ, thoáng mát.", None),
    163: ("Đầm mùa hè bé gái", "Đầm hè xinh xắn, chất cotton mềm, thấm hút mồ hôi.", None),
    164: ("Đầm xám thanh lịch", "Đầm xám dáng suông thanh lịch, phù hợp đi làm.", None),
    165: ("Đầm ngắn dáng xòe", "Đầm ngắn trẻ trung, dễ phối giày sneaker hoặc sandal.", None),
    166: ("Đầm kẻ caro tartan", "Đầm caro tartan phong cách cổ điển Anh quốc.", None),
    177: ("Đầm dạ hội đen", "Đầm dạ hội đen dáng dài, tôn dáng cho những buổi tiệc sang trọng.", None),
    178: ("Áo corset da kèm chân váy", "Set corset da và chân váy cá tính, tôn eo.", None),
    179: ("Áo corset kèm chân váy đen", "Set corset phối chân váy đen quyến rũ.", None),
    180: ("Đầm Pea", "Đầm dáng suông nhẹ nhàng, dễ mặc hằng ngày.", None),
    181: ("Bộ vest nữ Marni đỏ đen", "Bộ vest nữ phối đỏ đen nổi bật, phong cách quyền lực.", None),
    # Túi xách
    172: ("Túi xách nữ màu xanh", "Túi xách tay màu xanh trẻ trung, nhiều ngăn tiện dụng.", None),
    173: ("Túi da nữ Heshe", "Túi da thật Heshe mềm mại, đường may tỉ mỉ.", None),
    174: ("Túi xách nữ Prada", "Túi xách Prada thiết kế tinh giản, sang trọng.", None),
    175: ("Balo da PU màu trắng", "Balo da PU trắng thời trang, đựng vừa laptop 13 inch.", None),
    176: ("Túi xách nữ màu đen", "Túi xách đen thanh lịch, dễ phối mọi trang phục.", None),
    # Trang sức
    182: ("Bông tai pha lê xanh lá", "Bông tai pha lê xanh lá lấp lánh, nổi bật khi dự tiệc.", None),
    183: ("Bông tai oval xanh lá", "Bông tai mặt oval màu xanh lá thanh lịch.", None),
    184: ("Bông tai nhiệt đới", "Bông tai họa tiết nhiệt đới rực rỡ cho mùa hè.", None),
}

DEFAULT_VARIANTS = {
    "Làm đẹp": ("Quy cách", ["Tiêu chuẩn"], [1]),
    "Nước hoa": ("Dung tích", ["50ml", "100ml"], [1, 1.6]),
    "Nội thất": ("Màu sắc", ["Nâu gỗ"], [1]),
    "Trang trí nhà cửa": ("Quy cách", ["Tiêu chuẩn"], [1]),
    "Đồ dùng nhà bếp": ("Quy cách", ["Tiêu chuẩn"], [1]),
    "Bách hóa": ("Quy cách", ["Tiêu chuẩn"], [1]),
    "Thời trang nam": ("Kích cỡ", ["S", "M", "L", "XL"], [1, 1, 1, 1]),
    "Thời trang nữ": ("Kích cỡ", ["S", "M", "L"], [1, 1, 1]),
    "Túi xách": ("Màu sắc", ["Theo ảnh"], [1]),
    "Trang sức": ("Chất liệu", ["Mạ bạc", "Mạ vàng"], [1, 1.2]),
    "Kính mắt": ("Màu tròng", ["Đen", "Nâu trà"], [1, 1]),
    "Đồng hồ thời trang": ("Phiên bản", ["Tiêu chuẩn"], [1]),
    "Thể thao": ("Quy cách", ["Tiêu chuẩn"], [1]),
}
SHOE_SIZES = {"mens-shoes": ["39", "40", "41", "42"], "womens-shoes": ["36", "37", "38", "39"]}

# ── Description templates (per category) ─────────────────────────────────────

T = {
    "Điện thoại": dict(
        overview=["{name} là lựa chọn đáng cân nhắc cho người cần một chiếc điện thoại {brand} ổn định, bền bỉ cho công việc, học tập và giải trí mỗi ngày. Máy được phân phối chính hãng, nguyên hộp, đầy đủ phụ kiện đi kèm.",
                  "Với {name}, bạn có trải nghiệm mượt mà trong các tác vụ thường ngày như nhắn tin, mạng xã hội, xem video và chụp ảnh. {brand} tối ưu phần mềm giúp máy hoạt động ổn định và tiết kiệm pin."],
        highlights=["Màn hình hiển thị sắc nét, màu sắc tươi tắn, dễ nhìn ngoài trời",
                    "Camera chụp ảnh chi tiết, hỗ trợ chế độ chân dung và chụp đêm",
                    "Hiệu năng ổn định cho mạng xã hội, xem phim và chơi game nhẹ",
                    "Viên pin dung lượng tốt, đủ dùng cả ngày với nhu cầu cơ bản",
                    "Hỗ trợ sạc nhanh, rút ngắn thời gian chờ đợi",
                    "Bảo mật sinh trắc học, mở khóa nhanh và an toàn",
                    "Thiết kế cầm nắm chắc tay, hoàn thiện tỉ mỉ"],
        usage=["Sử dụng củ sạc và cáp chính hãng để đảm bảo an toàn cho pin",
               "Dán cường lực và dùng ốp lưng để hạn chế trầy xước khi va chạm",
               "Cập nhật phần mềm thường xuyên để nhận bản vá bảo mật mới nhất",
               "Tránh để máy ở nơi nhiệt độ cao hoặc tiếp xúc trực tiếp với nước",
               "Sao lưu dữ liệu định kỳ lên tài khoản đám mây"]),
    "Laptop": dict(
        overview=["{name} hướng đến người dùng cần một chiếc laptop {brand} mạnh mẽ, mỏng nhẹ cho công việc văn phòng, học tập và sáng tạo nội dung. Máy mới 100%, nguyên seal, kích hoạt bảo hành điện tử.",
                  "Thiết kế tinh tế cùng cấu hình mạnh giúp {name} xử lý mượt mà từ tác vụ văn phòng, lập trình đến chỉnh sửa ảnh và video cơ bản."],
        highlights=["Màn hình độ phân giải cao, hiển thị văn bản và hình ảnh sắc nét",
                    "Bàn phím hành trình tốt, gõ êm, có đèn nền tiện làm việc ban đêm",
                    "Thời lượng pin dài, đáp ứng một ngày làm việc",
                    "Vỏ máy chắc chắn, trọng lượng nhẹ dễ mang theo",
                    "Đa dạng cổng kết nối cho màn hình rời và thiết bị ngoại vi",
                    "Tản nhiệt hiệu quả, vận hành êm khi xử lý tác vụ nặng"],
        usage=["Đặt máy trên bề mặt phẳng, thoáng khí khi sử dụng lâu",
               "Không gập màn hình khi còn vật lạ trên bàn phím",
               "Vệ sinh bàn phím và khe tản nhiệt định kỳ",
               "Dùng túi chống sốc khi di chuyển"]),
    "Máy tính bảng": dict(
        overview=["{name} là trợ thủ giải trí và làm việc linh hoạt với màn hình lớn, phù hợp xem phim, đọc sách, học trực tuyến và ghi chú.",
                  "Máy tính bảng {brand} gọn nhẹ, dễ mang theo, kết nối liền mạch với hệ sinh thái thiết bị của hãng."],
        highlights=["Màn hình lớn sắc nét, lý tưởng để xem phim và đọc tài liệu",
                    "Loa âm thanh sống động cho trải nghiệm giải trí",
                    "Pin bền, dùng thoải mái nhiều giờ liền",
                    "Hỗ trợ bút cảm ứng và bàn phím rời (bán riêng)",
                    "Thiết kế mỏng nhẹ, cầm một tay thoải mái"],
        usage=["Dùng bao da để bảo vệ màn hình khi mang theo",
               "Thiết lập chế độ giới hạn thời gian sử dụng cho trẻ em",
               "Sạc bằng bộ sạc đúng công suất khuyến nghị"]),
    "Âm thanh": dict(
        overview=["{name} mang đến chất âm cân bằng, rõ ràng cho nhu cầu nghe nhạc, xem phim và đàm thoại hằng ngày.",
                  "Thiết bị âm thanh {brand} kết nối nhanh, ổn định và dễ sử dụng ngay từ lần đầu."],
        highlights=["Âm thanh chi tiết, dải trầm chắc, giọng hát rõ ràng",
                    "Kết nối không dây ổn định, độ trễ thấp",
                    "Thời lượng pin tốt, sạc nhanh tiện lợi",
                    "Thiết kế gọn nhẹ, đeo hoặc đặt lâu vẫn thoải mái",
                    "Micro đàm thoại rõ tiếng, lọc ồn môi trường"],
        usage=["Vệ sinh thiết bị bằng khăn mềm, khô",
               "Không để thiết bị tiếp xúc với nước nếu không hỗ trợ chống nước",
               "Giữ âm lượng vừa phải để bảo vệ thính giác"]),
    "Đồng hồ thông minh": dict(
        overview=["{name} giúp theo dõi sức khỏe, luyện tập và nhận thông báo ngay trên cổ tay, là người bạn đồng hành năng động mỗi ngày."],
        highlights=["Theo dõi nhịp tim, giấc ngủ và số bước chân",
                    "Nhiều chế độ luyện tập thể thao",
                    "Nhận thông báo cuộc gọi, tin nhắn tức thì",
                    "Chống nước khi rửa tay, đi mưa",
                    "Dây đeo dễ thay, phù hợp nhiều phong cách"],
        usage=["Đeo vừa khít cổ tay để cảm biến đo chính xác",
               "Lau khô đồng hồ sau khi tập luyện ra mồ hôi",
               "Sạc bằng đế sạc đi kèm"]),
    "Phụ kiện": dict(
        overview=["{name} là phụ kiện công nghệ hữu ích, giúp việc sử dụng thiết bị hằng ngày tiện lợi và an toàn hơn.",
                  "Phụ kiện {brand} hoàn thiện tốt, tương thích rộng và dễ dàng mang theo."],
        highlights=["Chất liệu bền bỉ, hoàn thiện chắc chắn",
                    "Thiết kế nhỏ gọn, dễ mang theo trong túi xách",
                    "Tương thích với nhiều dòng thiết bị phổ biến",
                    "Sử dụng đơn giản, không cần cài đặt phức tạp",
                    "Đạt các tiêu chuẩn an toàn điện"],
        usage=["Kiểm tra tính tương thích với thiết bị trước khi sử dụng",
               "Bảo quản nơi khô ráo, tránh va đập mạnh",
               "Không tự ý tháo rời sản phẩm"]),
    "Làm đẹp": dict(
        overview=["{name} là sản phẩm làm đẹp được nhiều tín đồ yêu thích nhờ kết cấu dễ dùng và hiệu quả thấy rõ. Sản phẩm phù hợp cho cả người mới bắt đầu lẫn người đã có kinh nghiệm.",
                  "Thêm {name} vào chu trình hằng ngày để giữ vẻ ngoài tươi tắn và tự tin hơn. Sản phẩm chính hãng, có tem nhãn phụ tiếng Việt."],
        highlights=["Kết cấu mịn nhẹ, dễ tán và dễ sử dụng",
                    "Lên màu chuẩn, bền màu nhiều giờ",
                    "Thành phần dịu nhẹ, hạn chế kích ứng",
                    "Bao bì nhỏ gọn, tiện mang theo",
                    "Không thử nghiệm trên động vật",
                    "Phù hợp nhiều loại da"],
        usage=["Thử sản phẩm trên vùng da nhỏ trước khi dùng lần đầu",
               "Đậy nắp kín sau khi sử dụng, tránh ánh nắng trực tiếp",
               "Ngưng sử dụng nếu có dấu hiệu kích ứng",
               "Sử dụng trong thời hạn ghi trên bao bì"]),
    "Nước hoa": dict(
        overview=["{name} là chai nước hoa {brand} mang dấu ấn riêng, giúp bạn tự tin và cuốn hút trong mọi hoàn cảnh. Mùi hương được phối trộn tinh tế với tầng hương đầu, giữa và cuối chuyển đổi nhẹ nhàng.",
                  "Một làn hương đẹp là phụ kiện vô hình hoàn thiện phong cách. {name} lưu hương tốt, toả hương vừa phải, phù hợp đi làm lẫn hẹn hò."],
        highlights=["Độ lưu hương tốt, từ 6 đến 8 tiếng tùy cơ địa",
                    "Độ toả hương vừa phải, lịch sự nơi công sở",
                    "Thiết kế chai sang trọng, thích hợp làm quà tặng",
                    "Hàng chính hãng, có hóa đơn và tem nhập khẩu",
                    "Phù hợp nhiều mùa trong năm"],
        usage=["Xịt lên các điểm mạch đập như cổ tay, sau tai và cổ",
               "Không chà xát sau khi xịt để giữ cấu trúc mùi hương",
               "Bảo quản nơi thoáng mát, tránh ánh nắng và nhiệt độ cao",
               "Đậy nắp sau khi dùng để hạn chế bay hơi"]),
    "Nội thất": dict(
        overview=["{name} kết hợp giữa công năng và thẩm mỹ, giúp không gian sống trở nên tiện nghi và sang trọng hơn. Sản phẩm được hoàn thiện tỉ mỉ từ vật liệu bền chắc.",
                  "Với kiểu dáng hài hòa, {name} dễ dàng phối cùng nhiều phong cách nội thất từ hiện đại, tối giản đến cổ điển."],
        highlights=["Vật liệu bền chắc, chịu lực tốt khi sử dụng lâu dài",
                    "Bề mặt hoàn thiện mịn, chống ẩm và hạn chế trầy xước",
                    "Thiết kế hài hòa, phù hợp nhiều phong cách nội thất",
                    "Giao hàng và lắp đặt tận nơi tại nội thành",
                    "Kết cấu chắc chắn, không cong vênh"],
        usage=["Lau chùi bằng khăn ẩm vắt kiệt, sau đó lau khô",
               "Tránh đặt sản phẩm dưới ánh nắng trực tiếp trong thời gian dài",
               "Không kéo lê khi di chuyển để bảo vệ chân đế và sàn nhà",
               "Kiểm tra và siết lại ốc vít định kỳ"]),
    "Trang trí nhà cửa": dict(
        overview=["{name} là điểm nhấn nhỏ nhưng tạo khác biệt lớn cho ngôi nhà, giúp không gian thêm ấm cúng và có cá tính riêng.",
                  "Món đồ trang trí {name} phù hợp phòng khách, phòng ngủ hay góc làm việc, đồng thời là món quà tân gia ý nghĩa."],
        highlights=["Thiết kế tinh tế, dễ kết hợp với nhiều phong cách",
                    "Chất liệu bền, giữ màu tốt theo thời gian",
                    "Kích thước vừa phải, dễ bố trí",
                    "Phù hợp làm quà tặng tân gia, sinh nhật",
                    "Dễ vệ sinh, ít bám bụi"],
        usage=["Đặt ở nơi khô ráo, tránh ẩm mốc",
               "Lau bụi định kỳ bằng khăn mềm",
               "Tránh va đập mạnh với các chi tiết dễ vỡ"]),
    "Đồ dùng nhà bếp": dict(
        overview=["{name} giúp việc nấu nướng hằng ngày trở nên nhanh gọn và thú vị hơn. Sản phẩm được làm từ vật liệu an toàn cho sức khỏe, dễ vệ sinh.",
                  "Một căn bếp gọn gàng cần những dụng cụ bền bỉ và tiện dụng. {name} là lựa chọn hợp lý cho cả người mới vào bếp và đầu bếp tại gia."],
        highlights=["Chất liệu an toàn thực phẩm, không chứa BPA",
                    "Thiết kế tiện dụng, cầm nắm chắc tay",
                    "Dễ vệ sinh, có thể rửa bằng máy rửa chén",
                    "Bền bỉ khi sử dụng hằng ngày",
                    "Kích thước gọn, tiết kiệm không gian bếp"],
        usage=["Rửa sạch trước lần sử dụng đầu tiên",
               "Không dùng miếng chà kim loại trên bề mặt chống dính",
               "Lau khô và cất nơi thoáng mát sau khi dùng",
               "Đọc kỹ hướng dẫn an toàn điện với thiết bị dùng điện"]),
    "Bách hóa": dict(
        overview=["{name} được tuyển chọn từ nhà cung cấp uy tín, đảm bảo tươi ngon và an toàn cho bữa ăn gia đình. Hàng được đóng gói cẩn thận và bảo quản đúng tiêu chuẩn đến tận tay bạn.",
                  "Đi chợ online tiện lợi với {name}: chất lượng ổn định, nguồn gốc rõ ràng, giao nhanh trong ngày tại nội thành."],
        highlights=["Nguồn gốc rõ ràng, có thông tin truy xuất",
                    "Đóng gói kín, đảm bảo vệ sinh an toàn thực phẩm",
                    "Bảo quản đúng nhiệt độ trong suốt quá trình vận chuyển",
                    "Giá tốt, thường xuyên có khuyến mãi",
                    "Giao nhanh, đổi mới nếu sản phẩm không đạt chất lượng"],
        usage=["Bảo quản theo hướng dẫn trên bao bì sau khi nhận hàng",
               "Sử dụng trước hạn dùng in trên bao bì",
               "Với thực phẩm tươi sống, nên chế biến trong 1–2 ngày",
               "Đóng kín bao bì sau khi mở"]),
    "Thời trang nam": dict(
        overview=["{name} mang phong cách nam tính, trẻ trung, dễ phối cùng quần jean, kaki hay quần tây. Chất vải thoáng mát, thấm hút tốt, phù hợp khí hậu nóng ẩm.",
                  "Một chiếc áo đẹp giúp bạn tự tin cả ngày dài. {name} có form vừa vặn, đường may chắc chắn, giữ dáng sau nhiều lần giặt."],
        highlights=["Chất vải mềm, thoáng khí, thấm hút mồ hôi",
                    "Form dáng vừa vặn, tôn dáng người mặc",
                    "Đường may tỉ mỉ, chắc chắn",
                    "Màu sắc bền, hạn chế phai khi giặt",
                    "Dễ phối đồ đi làm, đi chơi"],
        usage=["Giặt ở nhiệt độ dưới 40°C, lộn trái khi giặt",
               "Không dùng chất tẩy mạnh",
               "Phơi nơi thoáng mát, tránh nắng gắt",
               "Là ủi ở nhiệt độ trung bình"]),
    "Thời trang nữ": dict(
        overview=["{name} tôn lên nét nữ tính và thanh lịch, phù hợp nhiều dịp từ đi làm, dạo phố đến dự tiệc. Chất liệu mềm mại, đứng form và thoải mái khi mặc cả ngày.",
                  "Thiết kế của {name} chú trọng từng chi tiết, giúp nàng tự tin tỏa sáng với phong cách riêng."],
        highlights=["Chất liệu mềm mại, không gây bí bách",
                    "Thiết kế tôn dáng, che khuyết điểm khéo léo",
                    "Đường may tinh tế, hoàn thiện kỹ",
                    "Dễ phối với giày cao gót hoặc sneaker",
                    "Bảng size đa dạng, có tư vấn chọn size"],
        usage=["Giặt tay hoặc giặt máy chế độ nhẹ",
               "Không vắt mạnh để giữ form",
               "Phơi trong bóng râm, tránh phai màu",
               "Bảo quản bằng móc treo"]),
    "Giày dép": dict(
        overview=["{name} kết hợp giữa thời trang và sự thoải mái, phù hợp mang cả ngày dài. Đế giày êm, bám tốt, hỗ trợ di chuyển linh hoạt.",
                  "Một đôi giày đẹp là điểm nhấn của cả bộ trang phục. {name} có thiết kế bắt mắt, chất liệu bền và dễ vệ sinh."],
        highlights=["Đế êm, giảm áp lực lên bàn chân",
                    "Chất liệu bền, giữ form tốt",
                    "Lót trong thoáng khí, hạn chế mùi",
                    "Đế chống trơn trượt",
                    "Kiểu dáng thời trang, dễ phối đồ"],
        usage=["Vệ sinh bằng bàn chải mềm và khăn ẩm",
               "Không ngâm giày trong nước lâu",
               "Phơi nơi thoáng mát, tránh nắng gắt làm biến dạng",
               "Dùng giấy nhồi giữ form khi không sử dụng"]),
    "Túi xách": dict(
        overview=["{name} là phụ kiện không thể thiếu của phái đẹp, vừa tiện dụng vừa nâng tầm phong cách. Ngăn chứa được bố trí hợp lý cho điện thoại, ví và đồ trang điểm.",
                  "Thiết kế thanh lịch giúp {name} phù hợp cả khi đi làm lẫn đi chơi, dễ dàng phối với nhiều trang phục."],
        highlights=["Chất liệu bền đẹp, đường may chắc chắn",
                    "Nhiều ngăn tiện sắp xếp đồ dùng",
                    "Khóa kéo trơn tru, an toàn",
                    "Quai đeo chắc chắn, có thể điều chỉnh",
                    "Kiểu dáng thời trang, không lỗi mốt"],
        usage=["Lau bằng khăn mềm, tránh hóa chất tẩy rửa",
               "Nhồi giấy giữ form khi cất trữ",
               "Tránh để túi ở nơi ẩm ướt",
               "Không đựng vật quá nặng so với tải trọng của túi"]),
    "Trang sức": dict(
        overview=["{name} là điểm nhấn tinh tế giúp gương mặt thêm rạng rỡ. Thiết kế nổi bật nhưng vẫn thanh lịch, phù hợp đi tiệc lẫn đi làm.",
                  "Món trang sức {name} được chế tác tỉ mỉ, là món quà ý nghĩa dành tặng người thương."],
        highlights=["Chế tác tỉ mỉ, đá đính chắc chắn",
                    "Chất liệu hạn chế kích ứng da",
                    "Thiết kế nổi bật, dễ phối trang phục",
                    "Hộp đựng sang trọng, sẵn sàng làm quà",
                    "Trọng lượng nhẹ, đeo lâu không mỏi"],
        usage=["Tháo trang sức khi tắm, bơi hoặc tập thể thao",
               "Tránh tiếp xúc với nước hoa, mỹ phẩm",
               "Bảo quản riêng trong hộp để tránh trầy xước",
               "Lau bằng khăn mềm sau khi đeo"]),
    "Kính mắt": dict(
        overview=["{name} bảo vệ đôi mắt khỏi tia UV và ánh nắng gắt, đồng thời là phụ kiện thời trang giúp bạn thêm phong cách khi xuống phố hay đi du lịch."],
        highlights=["Tròng kính chống tia UV400",
                    "Gọng nhẹ, đeo lâu không đau tai và sống mũi",
                    "Kiểu dáng thời trang, hợp nhiều khuôn mặt",
                    "Kèm hộp đựng và khăn lau",
                    "Bản lề chắc chắn"],
        usage=["Dùng khăn chuyên dụng để lau tròng kính",
               "Cất vào hộp khi không sử dụng",
               "Không để kính trong xe dưới trời nắng nóng",
               "Gập và mở kính bằng hai tay để giữ bản lề"]),
    "Đồng hồ thời trang": dict(
        overview=["{name} là biểu tượng của phong cách và đẳng cấp, khẳng định gu thẩm mỹ của người đeo. Bộ máy vận hành chính xác, hoàn thiện tinh xảo đến từng chi tiết.",
                  "Một chiếc đồng hồ đẹp không chỉ để xem giờ mà còn là món trang sức thể hiện cá tính. {name} phù hợp đeo hằng ngày và cả những dịp quan trọng."],
        highlights=["Bộ máy vận hành chính xác, bền bỉ",
                    "Mặt kính chống trầy xước",
                    "Khả năng chống nước khi đi mưa, rửa tay",
                    "Dây đeo thoải mái, dễ điều chỉnh",
                    "Hộp và giấy tờ đầy đủ, phù hợp làm quà tặng"],
        usage=["Tránh va đập mạnh và từ trường",
               "Không chỉnh giờ khi đồng hồ đang ở trong nước",
               "Bảo dưỡng định kỳ tại trung tâm uy tín",
               "Lau khô sau khi tiếp xúc với nước"]),
    "Thể thao": dict(
        overview=["{name} đồng hành cùng bạn trong những buổi tập luyện và thi đấu, giúp nâng cao kỹ năng và tận hưởng niềm vui vận động.",
                  "Dụng cụ thể thao {name} có chất lượng ổn định, phù hợp cho người mới tập lẫn người chơi phong trào."],
        highlights=["Chất liệu bền, chịu được cường độ tập luyện cao",
                    "Kích thước và trọng lượng theo tiêu chuẩn",
                    "Bám tay, kiểm soát tốt",
                    "Phù hợp tập luyện và thi đấu phong trào",
                    "Giá hợp lý cho câu lạc bộ và trường học"],
        usage=["Khởi động kỹ trước khi tập luyện",
               "Vệ sinh dụng cụ sau mỗi buổi tập",
               "Bảo quản nơi khô ráo, tránh nhiệt độ cao",
               "Kiểm tra dụng cụ trước khi sử dụng để đảm bảo an toàn"]),
}

# Store policy per category: (warranty, return policy). Shipping depends on the item size.
POLICY = {
    "Điện thoại": ("Bảo hành chính hãng 12 tháng", "1 đổi 1 trong 30 ngày nếu lỗi do nhà sản xuất"),
    "Laptop": ("Bảo hành chính hãng 24 tháng", "1 đổi 1 trong 15 ngày nếu lỗi do nhà sản xuất"),
    "Máy tính bảng": ("Bảo hành chính hãng 12 tháng", "1 đổi 1 trong 30 ngày nếu lỗi do nhà sản xuất"),
    "Âm thanh": ("Bảo hành chính hãng 12 tháng", "1 đổi 1 trong 15 ngày nếu lỗi do nhà sản xuất"),
    "Đồng hồ thông minh": ("Bảo hành chính hãng 12 tháng", "1 đổi 1 trong 15 ngày nếu lỗi do nhà sản xuất"),
    "Phụ kiện": ("Bảo hành 6 tháng", "Đổi mới trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Làm đẹp": ("Sản phẩm tiêu hao, không áp dụng bảo hành", "Đổi trả trong 7 ngày khi sản phẩm còn nguyên seal"),
    "Nước hoa": ("Cam kết chính hãng, hoàn tiền 200% nếu phát hiện hàng giả", "Đổi trả trong 7 ngày khi sản phẩm còn nguyên seal"),
    "Nội thất": ("Bảo hành kết cấu 24 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất hoặc vận chuyển"),
    "Trang trí nhà cửa": ("Bảo hành 3 tháng", "Đổi trả trong 7 ngày nếu sản phẩm bị vỡ, hỏng khi nhận"),
    "Đồ dùng nhà bếp": ("Bảo hành 6 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Bách hóa": ("Không áp dụng bảo hành", "Đổi mới trong 24 giờ nếu sản phẩm hư hỏng khi nhận"),
    "Thời trang nam": ("Không áp dụng bảo hành", "Đổi size, đổi mẫu trong 15 ngày khi còn nguyên tem mác"),
    "Thời trang nữ": ("Không áp dụng bảo hành", "Đổi size, đổi mẫu trong 15 ngày khi còn nguyên tem mác"),
    "Giày dép": ("Bảo hành keo, đế 3 tháng", "Đổi size trong 15 ngày khi chưa qua sử dụng"),
    "Túi xách": ("Bảo hành khóa kéo, quai đeo 6 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Trang sức": ("Bảo hành độ bền lớp mạ 6 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Kính mắt": ("Bảo hành gọng 6 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Đồng hồ thời trang": ("Bảo hành bộ máy 24 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
    "Thể thao": ("Bảo hành 3 tháng", "Đổi trả trong 7 ngày nếu lỗi do nhà sản xuất"),
}
BULKY_CATEGORIES = {"Nội thất"}


def rng_for(name: str) -> random.Random:
    return random.Random(int(hashlib.md5(name.encode("utf-8")).hexdigest()[:12], 16))


def vnd(usd: float) -> int:
    v = usd * USD_TO_VND
    step = 1_000 if v < 200_000 else 10_000
    return max(9_900, math.ceil(v / step) * step - (100 if step == 1_000 else 1_000))


def build_description(name, brand, category, intro, images, variants, policy, rng):
    t = T[category]
    shown_brand = brand or "chính hãng"
    lines = [intro.strip(), "", rng.choice(t["overview"]).format(name=name, brand=shown_brand)]

    lines += ["", "## Điểm nổi bật"]
    lines += [f"- {h}" for h in rng.sample(t["highlights"], min(4, len(t["highlights"])))]
    if images:
        lines += ["", f"![{name}]({images[0]})"]

    lines += ["", "## Thông tin sản phẩm"]
    if brand:
        lines.append(f"- Thương hiệu: {brand}")
    lines.append(f"- Danh mục: {category}")
    attrs = {}
    for v in variants:
        for k, val in v["attributes"].items():
            attrs.setdefault(k, [])
            if val not in attrs[k]:
                attrs[k].append(val)
    for k, vals in attrs.items():
        lines.append(f"- {k}: {', '.join(vals)}")
    lines.append("- Tình trạng: Hàng mới 100%")
    if len(images) > 1:
        lines += ["", f"![{name} - góc nhìn khác]({images[1]})"]

    lines += ["", "## Hướng dẫn sử dụng và bảo quản"]
    lines += [f"- {u}" for u in rng.sample(t["usage"], min(3, len(t["usage"])))]
    if len(images) > 2:
        lines += ["", f"![{name} - chi tiết]({images[2]})"]

    lines += ["", "## Bảo hành và đổi trả"]
    lines += [f"- {p}" for p in policy]
    lines += ["", f"Mua {name} chính hãng tại cửa hàng, thanh toán khi nhận hàng (COD) hoặc qua ví điện tử, "
                  f"miễn phí vận chuyển cho đơn từ 1.000.000₫."]
    return "\n".join(lines)


def policy_for(category):
    warranty, returns = POLICY[category]
    if category == "Bách hóa":
        shipping = "Giao nhanh trong 2 giờ tại nội thành, kiểm tra hàng trước khi thanh toán"
    elif category in BULKY_CATEGORIES:
        shipping = "Giao hàng và lắp đặt trong 3–5 ngày làm việc"
    else:
        shipping = "Giao trong 1–2 ngày làm việc, nội thành có giao nhanh trong ngày"
    return [warranty, shipping, returns]


# ── Sibling products: 2 extra editions per base product (per category) ────────
# (name format, intro format, price multiplier, single variant or None to keep the base variants)
SIBLINGS = {
    "Điện thoại": [
        ("{n} - Bản giới hạn", "Phiên bản giới hạn của {n} với hộp và phụ kiện thiết kế riêng, số lượng có hạn.", 1.12, None),
        ("Combo {n} kèm ốp lưng và cường lực", "Combo tiết kiệm gồm {n}, ốp lưng chống sốc và kính cường lực dán sẵn.", 1.06, None)],
    "Laptop": [
        ("{n} - Bản nâng cấp", "Phiên bản nâng cấp của {n} với cấu hình mạnh hơn cho công việc nặng.", 1.18, None),
        ("Combo {n} kèm balo và chuột", "Combo gồm {n}, balo chống sốc và chuột không dây.", 1.05, None)],
    "Máy tính bảng": [
        ("{n} - Bản LTE", "Phiên bản hỗ trợ SIM 4G của {n}, kết nối mọi lúc mọi nơi.", 1.15, None),
        ("Combo {n} kèm bao da bàn phím", "Combo gồm {n} và bao da kèm bàn phím, biến máy tính bảng thành trợ thủ làm việc.", 1.12, None)],
    "Âm thanh": [
        ("{n} - Phiên bản đặc biệt", "Phiên bản phối màu đặc biệt của {n}, chất âm giữ nguyên.", 1.1, None),
        ("Combo {n} kèm hộp đựng chống sốc", "Combo gồm {n} và hộp đựng chống sốc tiện mang theo.", 1.05, None)],
    "Đồng hồ thông minh": [
        ("{n} - Bản dây thép", "Phiên bản {n} đi kèm dây thép không gỉ sang trọng.", 1.15, None),
        ("Combo {n} kèm dây thể thao", "Combo gồm {n} và một dây đeo thể thao thay thế.", 1.05, None)],
    "Phụ kiện": [
        ("{n} - Phiên bản nâng cấp", "Phiên bản nâng cấp của {n}, hoàn thiện tốt hơn và bền hơn.", 1.2, None),
        ("Combo 2 {n}", "Combo 2 sản phẩm {n}, tiết kiệm hơn so với mua lẻ.", 1.85, ("Quy cách", "Combo 2"))],
    "Làm đẹp": [
        ("Set quà tặng {n}", "Set quà tặng gồm {n} cùng túi đựng xinh xắn, phù hợp tặng bạn bè và người thân.", 1.35, None),
        ("{n} - Bản mini", "Phiên bản mini của {n}, nhỏ gọn để mang theo khi đi du lịch.", 0.55, ("Quy cách", "Mini"))],
    "Nước hoa": [
        ("Set quà {n}", "Set quà gồm {n} và sữa dưỡng thể cùng mùi hương, đóng hộp sang trọng.", 1.3, None),
        ("{n} - Chiết 10ml", "Bản chiết 10ml của {n}, tiện thử mùi hoặc mang theo trong túi xách.", 0.2, ("Dung tích", "10ml"))],
    "Nội thất": [
        ("{n} - Mẫu 2025", "Mẫu cập nhật 2025 của {n} với đường nét hiện đại hơn.", 1.08, None),
        ("{n} - Bản cao cấp", "Phiên bản cao cấp của {n}, vật liệu và hoàn thiện tốt hơn.", 1.3, None)],
    "Trang trí nhà cửa": [
        ("{n} - Mẫu mới", "Mẫu mới của {n} với màu sắc tươi tắn hơn.", 1.05, None),
        ("Combo 2 {n}", "Combo 2 {n} để trang trí đồng bộ cho nhiều góc trong nhà.", 1.85, ("Quy cách", "Combo 2"))],
    "Đồ dùng nhà bếp": [
        ("{n} - Bản cao cấp", "Phiên bản cao cấp của {n}, chất liệu dày dặn và bền hơn.", 1.35, None),
        ("Combo 2 {n}", "Combo 2 {n}, tiện dùng song song hoặc làm quà tặng.", 1.85, ("Quy cách", "Combo 2"))],
    "Bách hóa": [
        ("{n} - Hàng tuyển chọn", "{n} loại tuyển chọn, chất lượng đồng đều và được kiểm tra kỹ hơn.", 1.4, None),
        ("{n} - Gói tiết kiệm", "Gói tiết kiệm của {n} cho gia đình dùng nhiều, giá tốt hơn mua lẻ.", 2.6, ("Quy cách", "Gói tiết kiệm"))],
    "Thời trang nam": [
        ("{n} - Bộ sưu tập Thu Đông", "Thiết kế {n} trong bộ sưu tập Thu Đông, chất vải dày dặn hơn.", 1.15, None),
        ("{n} - Form rộng", "Phiên bản form rộng của {n}, thoải mái và phong cách.", 1.05, None)],
    "Thời trang nữ": [
        ("{n} - Bộ sưu tập Xuân Hè", "Thiết kế {n} trong bộ sưu tập Xuân Hè, chất vải nhẹ và thoáng hơn.", 1.1, None),
        ("{n} - Bản dài tay", "Phiên bản dài tay của {n}, kín đáo và thanh lịch.", 1.12, None)],
    "Giày dép": [
        ("{n} - Phối màu mới", "Phối màu mới của {n}, dễ kết hợp với nhiều trang phục.", 1.05, None),
        ("{n} - Bản giới hạn", "Phiên bản giới hạn của {n}, số lượng có hạn.", 1.3, None)],
    "Túi xách": [
        ("{n} - Mẫu mini", "Phiên bản mini của {n}, gọn nhẹ cho những buổi dạo phố.", 0.75, None),
        ("{n} - Bản giới hạn", "Phiên bản giới hạn của {n} với chi tiết kim loại mạ vàng.", 1.3, None)],
    "Trang sức": [
        ("{n} - Bộ quà tặng", "{n} đóng trong hộp quà sang trọng, kèm thiệp chúc mừng.", 1.25, None),
        ("{n} - Mẫu mới", "Mẫu mới của {n} với kiểu dáng tinh tế hơn.", 1.05, None)],
    "Kính mắt": [
        ("{n} - Tròng phân cực", "Phiên bản tròng phân cực của {n}, giảm chói khi lái xe và đi biển.", 1.25, None),
        ("{n} - Gọng kim loại", "Phiên bản gọng kim loại của {n}, bền và sang trọng hơn.", 1.15, None)],
    "Đồng hồ thời trang": [
        ("{n} - Bản giới hạn", "Phiên bản giới hạn của {n}, đánh số riêng trên nắp lưng.", 1.25, None),
        ("{n} - Dây kim loại", "Phiên bản {n} đi kèm dây kim loại thay cho dây nguyên bản.", 1.08, None)],
    "Thể thao": [
        ("{n} - Bản thi đấu", "Phiên bản thi đấu của {n}, đạt tiêu chuẩn cho giải phong trào.", 1.3, None),
        ("Combo tập luyện {n}", "Combo tập luyện gồm {n} và túi đựng, tiện mang ra sân.", 1.8, ("Quy cách", "Combo tập luyện"))],
}


def round_vnd(value: float) -> int:
    step = 1_000 if value < 200_000 else 10_000
    return max(9_900, math.ceil(value / step) * step - (100 if step == 1_000 else 1_000))


def add_siblings(catalog):
    names = {p["name"] for p in catalog["products"]}
    sibling_names = {fmt.format(n=p["name"]) for p in catalog["products"] for fmt, *_ in SIBLINGS[p["category"]]}
    bases = [p for p in catalog["products"] if p["name"] not in sibling_names]
    added = 0
    for base in bases:
        intro_base = base["description"].split("\n")[0]
        for k, (fmt, intro_fmt, mult, single) in enumerate(SIBLINGS[base["category"]], start=1):
            name = fmt.format(n=base["name"])
            if name in names:
                continue
            rng = rng_for(name)
            imgs = base["images"]
            shift = k % len(imgs) if imgs else 0
            images = imgs[shift:] + imgs[:shift]
            if single:
                min_price = min(v["price"] for v in base["variants"])
                variants = [{"attributes": {single[0]: single[1]}, "price": round_vnd(min_price * mult),
                             "stock": rng.randint(5, 200)}]
            else:
                variants = [{"attributes": dict(v["attributes"]), "price": round_vnd(v["price"] * mult),
                             "stock": 0 if rng.random() < 0.05 else rng.randint(5, 200)} for v in base["variants"]]
            catalog["products"].append({
                "name": name,
                "brand": base["brand"],
                "category": base["category"],
                "description": build_description(name, base["brand"], base["category"],
                                                 intro_fmt.format(n=base["name"]) + " " + intro_base,
                                                 images, variants, policy_for(base["category"]), rng),
                "status": "INACTIVE" if rng.random() < 0.04 else "ACTIVE",
                "thumbnail": images[0] if len(imgs) > 1 else base["thumbnail"],
                "images": images,
                "variants": variants,
            })
            names.add(name)
            added += 1
    return added


def main(dummy_path: str):
    dummy = json.loads(Path(dummy_path).read_text(encoding="utf-8"))["products"]
    by_id = {p["id"]: p for p in dummy}
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))

    # Categories
    existing_cats = {c["name"] for c in catalog["categories"]}
    for dummy_cat, vn_cat in DUMMY_TO_CATEGORY.items():
        if vn_cat in existing_cats:
            continue
        first = next(p for p in dummy if p["category"] == dummy_cat)
        catalog["categories"].append({"name": vn_cat, "description": NEW_CATEGORIES[vn_cat], "imageUrl": first["thumbnail"]})
        existing_cats.add(vn_cat)

    # Rewrite curated product descriptions (only short ones, so re-running is a no-op)
    for p in catalog["products"]:
        if len(p["description"]) > 400:
            continue
        p["description"] = build_description(p["name"], p["brand"], p["category"], p["description"],
                                             p["images"], p["variants"], policy_for(p["category"]), rng_for(p["name"]))

    # New products
    existing_names = {p["name"] for p in catalog["products"]}
    existing_brands = {b["name"] for b in catalog["brands"]}
    for index, (pid, (name, intro, spec)) in enumerate(P.items()):
        if name in existing_names:
            continue
        d = by_id[pid]
        category = DUMMY_TO_CATEGORY[d["category"]]
        brand = d.get("brand")
        rng = rng_for(name)
        if brand and brand not in existing_brands:
            catalog["brands"].append({"name": brand, "description": f"Thương hiệu {brand} với các sản phẩm {category.lower()} được ưa chuộng."})
            existing_brands.add(brand)

        attr, values, mults = spec or DEFAULT_VARIANTS.get(category, ("Quy cách", ["Tiêu chuẩn"], [1]))
        if d["category"] in SHOE_SIZES:
            attr, values, mults = "Kích cỡ", SHOE_SIZES[d["category"]], [1] * 4
        base = vnd(d["price"])
        variants = []
        for value, mult in zip(values, mults):
            price = base if mult == 1 else vnd(d["price"] * mult)
            stock = 0 if rng.random() < 0.05 else rng.randint(8, 250)
            variants.append({"attributes": {attr: value}, "price": price, "stock": stock})

        status = "INACTIVE" if index % 29 == 11 else "DRAFT" if index % 37 == 23 else "ACTIVE"
        catalog["products"].append({
            "name": name,
            "brand": brand,
            "category": category,
            "description": build_description(name, brand, category, intro, d["images"], variants,
                                             policy_for(category), rng),
            "status": status,
            "thumbnail": d["thumbnail"],
            "images": d["images"],
            "variants": variants,
        })
        existing_names.add(name)

    add_siblings(catalog)

    CATALOG.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(catalog['categories'])} categories, {len(catalog['brands'])} brands, {len(catalog['products'])} products")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
