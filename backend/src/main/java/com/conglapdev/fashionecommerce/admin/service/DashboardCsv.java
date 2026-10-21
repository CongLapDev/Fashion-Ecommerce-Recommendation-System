package com.conglapdev.fashionecommerce.admin.service;

import com.conglapdev.fashionecommerce.admin.dto.*;
import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class DashboardCsv {
    private DashboardCsv() {}
    public static String text(String value) {
        if(value==null)return "\"\"";
        String probe=value.stripLeading();
        if(!probe.isEmpty() && ("=+-@".indexOf(probe.charAt(0))>=0 || value.charAt(0)=='\t' || value.charAt(0)=='\r' || value.charAt(0)=='\n')) value="'"+value;
        return "\""+value.replace("\"","\"\"")+"\"";
    }
    private static void row(StringBuilder csv,Object...values) {
        for(int i=0;i<values.length;i++){if(i>0)csv.append(',');Object v=values[i];csv.append(v instanceof Number?v.toString():text(v==null?null:v.toString()));}csv.append("\r\n");
    }
    public static byte[] write(DashboardOverview report,DashboardOrderReader.Series series,
            List<DashboardOrderReader.TopProduct> products,List<DashboardTopCustomer> customers,DashboardUserReader.Overview users) {
        StringBuilder csv=new StringBuilder("\uFEFF");
        row(csv,"HCL Fashion — Báo cáo kinh doanh");row(csv,"Từ ngày",report.window().from(),"Đến ngày",report.window().to());
        row(csv,"Múi giờ",report.timezone(),"Chốt số liệu",report.window().asOf());
        row(csv,"Định nghĩa","Doanh thu hàng hóa = subtotal - discount, không ship; giao và PAID. Hàng trả ghi tại thời điểm duyệt; không phải tiền đã refund.");
        row(csv,"Chỉ số","Giá trị");var k=report.current();
        row(csv,"Doanh thu giao hàng",k.deliveredRevenue());row(csv,"Điều chỉnh hàng trả",k.returnDeduction());row(csv,"Doanh thu sau điều chỉnh",k.adjustedRevenue());
        row(csv,"Đơn đặt trong kỳ",k.placedOrders());row(csv,"Đơn ghi nhận doanh thu",k.deliveredOrders());row(csv,"AOV chưa trừ return",k.aov());row(csv,"Tỷ lệ hủy (%)",k.cancellationRate());
        row(csv,"Ngày","Doanh thu giao","Hàng trả","Sau điều chỉnh","Đơn ghi nhận doanh thu");
        for(var d:series.daily())row(csv,d.date(),d.deliveredRevenue(),d.returnDeduction(),d.deliveredRevenue().subtract(d.returnDeduction()),d.deliveredOrders());
        row(csv,"Danh mục","Doanh thu giao","Hàng trả","Sau điều chỉnh","Dữ liệu lịch sử xấp xỉ");
        for(var c:series.categories())row(csv,c.name(),c.deliveredRevenue(),c.returnDeduction(),c.adjustedRevenue(),c.historicalApproximation());
        row(csv,"Sản phẩm top theo lượng giao","Số lượng giao","Giá trị giao","Số lượng trả trong kỳ","Khoản trả trong kỳ");
        for(var p:products)row(csv,p.name(),p.soldQuantity(),p.soldAmount(),p.returnedQuantity(),p.returnAmount());
        row(csv,"Khách top theo giá trị giao","Email","Đơn ghi nhận doanh thu","Giá trị giao","Khoản trả trong kỳ");
        for(var c:customers)row(csv,c.name(),c.email(),c.orders(),c.deliveredRevenue(),c.returnDeduction());
        row(csv,"Tài khoản hiện có",users.totalUsers(),"Đăng ký trong kỳ",users.newUsers());
        row(csv,"Đơn thiếu bằng chứng giao/thanh toán (toàn hệ thống)",report.excludedDeliveryEvidence());
        byte[] result=csv.toString().getBytes(StandardCharsets.UTF_8);
        if(result.length>5_000_000)throw new IllegalStateException("Dashboard export size exceeded");
        return result;
    }
}
