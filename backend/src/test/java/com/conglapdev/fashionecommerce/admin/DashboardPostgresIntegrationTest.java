package com.conglapdev.fashionecommerce.admin;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.admin.dto.DashboardQuery;
import com.conglapdev.fashionecommerce.admin.service.*;
import com.conglapdev.fashionecommerce.auth.service.JwtService;
import com.conglapdev.fashionecommerce.order.service.DashboardOrderAdapter;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMessagingConfig.class,DashboardPostgresIntegrationTest.TimeConfig.class})
@Testcontainers
class DashboardPostgresIntegrationTest {
    static final Instant NOW=Instant.parse("2026-10-21T05:00:00Z");
    @Container static final PostgreSQLContainer<?> PG=new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",PG::getJdbcUrl);r.add("spring.datasource.username",PG::getUsername);r.add("spring.datasource.password",PG::getPassword);
        r.add("spring.datasource.driver-class-name",PG::getDriverClassName);r.add("spring.flyway.enabled",()->"true");
        r.add("spring.jpa.hibernate.ddl-auto",()->"validate");r.add("spring.jpa.properties.hibernate.dialect",()->"org.hibernate.dialect.PostgreSQLDialect");
    }
    @TestConfiguration static class TimeConfig { @Bean @Primary Clock reportingClock(){return Clock.fixed(NOW,ZoneOffset.UTC);} }
    @Autowired JdbcTemplate jdbc;
    @Autowired DashboardService reports;
    @Autowired DashboardOrderAdapter orderReports;
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired UserRepository users;
    UUID admin,customer,category,brand,product;
    DashboardQuery today(){return new DashboardQuery("custom",LocalDate.of(2026,10,21),LocalDate.of(2026,10,21),NOW);}
    @BeforeEach void fixture(){
        jdbc.execute("TRUNCATE users,products,brands,categories CASCADE");admin=user("admin","ROLE_ADMIN");customer=user("customer","ROLE_CUSTOMER");
        category=UUID.randomUUID();brand=UUID.randomUUID();product=UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Shirts','shirts')",category);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'Brand','brand')",brand);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES (?,?,?,'Shirt','shirt',100000,'ACTIVE')",product,category,brand);
    }
    UUID user(String name,String role){UUID id=UUID.randomUUID();jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,created_at) VALUES (?,?,?,?,?,?)",id,name+"@example.com",name,"fixture-only",name,ts(NOW.minusSeconds(60)));jdbc.update("INSERT INTO user_roles SELECT ?,id FROM roles WHERE name=?",id,role);return id;}
    UUID order(String number,String status,String payment,String method,Instant ordered,Instant delivered,int subtotal,int discount){
        UUID id=UUID.randomUUID();jdbc.update("""
            INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,
            subtotal,discount_amount,shipping_fee,total_amount,status,payment_status,payment_method,ordered_at)
            VALUES (?,?,?,'Receiver','0900000000','HCM','Q1','Street',?,?,30000,?,?,?,?,?)
            """,id,number,customer,subtotal,discount,subtotal-discount+30000,status,payment,method,ts(ordered));
        if(delivered!=null)history(id,"DELIVERED",delivered,null);
        return id;
    }
    void history(UUID id,String status,Instant at,String note){jdbc.update("INSERT INTO order_status_history(order_id,status,created_at,note) VALUES (?,?,?,?)",id,status,ts(at),note);}
    UUID line(UUID order,int cents,boolean captured){UUID id=UUID.randomUUID();BigDecimal amount=BigDecimal.valueOf(cents,2);jdbc.update("""
        INSERT INTO order_items(id,order_id,product_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal,category_id_snapshot,category_name_snapshot)
        VALUES (?,?,?,'Shirt','QA',?,1,?,?,?)
        """,id,order,product,amount,amount,captured?category:null,captured?"Shirts":null);return id;}
    void approved(UUID id,Instant at){jdbc.update("INSERT INTO order_returns(order_id,user_id,status,reason,requested_at,decided_at,decided_by) VALUES (?,?,'APPROVED','QA',?,?,?)",id,customer,ts(at.minusSeconds(1)),ts(at),admin);jdbc.update("UPDATE orders SET status='RETURNED' WHERE id=?",id);}

    @Test void saleAndReturnUseDifferentPeriodsAndShippingNeverEntersRevenue(){
        var old=order("OLD","DELIVERED","PAID","COD",NOW.minusSeconds(3*86400),NOW.minusSeconds(2*86400),200000,20000);line(old,20000000,false);approved(old,NOW.minusSeconds(1));
        var current=order("NEW","COMPLETED","PAID","COD",NOW.minusSeconds(60),NOW.minusSeconds(30),100000,10000);line(current,10000000,true);
        history(current,"DELIVERED",NOW.minusSeconds(10),null);
        var result=reports.overview(today()).current();
        assertThat(result.deliveredRevenue()).isEqualByComparingTo("90000");assertThat(result.returnDeduction()).isEqualByComparingTo("180000");
        assertThat(result.adjustedRevenue()).isEqualByComparingTo("-90000");assertThat(result.aov()).isEqualByComparingTo("90000");assertThat(result.deliveredOrders()).isEqualTo(1);
        var historical=reports.overview(new DashboardQuery("custom",LocalDate.of(2026,10,19),LocalDate.of(2026,10,19),NOW));
        assertThat(historical.current().deliveredRevenue()).isEqualByComparingTo("180000");
        var series=reports.series(today());assertThat(series.categories().stream().map(c->c.adjustedRevenue()).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("-90000");
        assertThat(series.categories()).anyMatch(c->c.name().equals("Không xác định")&&c.historicalApproximation());
        jdbc.update("UPDATE orders SET updated_at=? WHERE id=?",ts(NOW.minusSeconds(1)),current);
        assertThat(reports.series(today()).statuses()).singleElement().satisfies(s->assertThat(s.label()).isEqualTo("COMPLETED"));
    }
    @Test void exactVietnamDayBoundaryAndZeroDenominators(){
        order("BEFORE","DELIVERED","PAID","COD",NOW.minusSeconds(2*86400),Instant.parse("2026-10-20T16:59:59.999999Z"),100000,0);
        order("AT","DELIVERED","PAID","COD",NOW.minusSeconds(2*86400),Instant.parse("2026-10-20T17:00:00Z"),100000,0);
        var r=reports.overview(today());assertThat(r.current().deliveredRevenue()).isEqualByComparingTo("100000");
        assertThat(r.current().cancellationRate()).isNull();assertThat(r.window().fromInclusive()).isEqualTo(Instant.parse("2026-10-20T17:00:00Z"));
        var empty=reports.overview(new DashboardQuery("custom",LocalDate.of(2026,10,1),LocalDate.of(2026,10,1),NOW));
        assertThat(empty.current().aov()).isNull();assertThat(empty.current().cancellationRate()).isNull();assertThat(empty.growthPercent().get("aov")).isNull();
    }
    @Test void unpaidAndUnshippedDoNotCountAndLatePaidUsesEvidenceNotUpdatedAt(){
        order("UNPAID","DELIVERED","PENDING","ZALOPAY",NOW.minusSeconds(60),NOW.minusSeconds(30),100000,0);
        order("NOTDELIVERED","CONFIRMED","PAID","COD",NOW.minusSeconds(60),null,100000,0);
        var late=order("LATE","DELIVERED","PAID","ZALOPAY",NOW.minusSeconds(3*86400),NOW.minusSeconds(2*86400),100000,0);
        history(late,"DELIVERED",NOW.minusSeconds(10),"ZaloPay payment confirmed");jdbc.update("UPDATE orders SET updated_at=? WHERE id=?",ts(NOW.minusSeconds(86400)),late);
        var r=reports.overview(today()).current();assertThat(r.deliveredRevenue()).isEqualByComparingTo("100000");assertThat(r.deliveredOrders()).isEqualTo(1);
        assertThat(reports.overview(today()).excludedDeliveryEvidence()).isGreaterThan(0);
    }
    @Test void returnOnlyPeriodIsNegativeAndRefundFlagDoesNotDeductTwice(){
        var id=order("RETURN","DELIVERED","PAID","COD",NOW.minusSeconds(3*86400),NOW.minusSeconds(2*86400),100000,10000);approved(id,NOW.minusSeconds(1));
        jdbc.update("UPDATE orders SET payment_status='REFUNDED' WHERE id=?",id);
        assertThat(reports.overview(today()).current().adjustedRevenue()).isEqualByComparingTo("-90000");
        assertThat(reports.overview(today()).current().aov()).isNull();
        assertThat(reports.overview(new DashboardQuery("custom",LocalDate.of(2026,10,19),LocalDate.of(2026,10,19),NOW)).current().deliveredRevenue()).isEqualByComparingTo("90000");
    }
    @Test void allocationReconcilesEveryCentAndPreservesKnownCategorySnapshots(){
        var id=order("CENTS","DELIVERED","PAID","COD",NOW.minusSeconds(60),NOW.minusSeconds(10),0,0);
        jdbc.update("UPDATE orders SET subtotal=0.03,discount_amount=0.01,total_amount=30000.02 WHERE id=?",id);
        line(id,1,true);line(id,1,true);line(id,1,true);
        var rows=jdbc.queryForList("SELECT net_amount FROM order_reporting_lines WHERE order_id=? ORDER BY item_id",BigDecimal.class,id);
        assertThat(rows).containsExactly(new BigDecimal("0.01"),new BigDecimal("0.01"),new BigDecimal("0.00"));
        assertThat(rows.stream().reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("0.02");
        jdbc.update("UPDATE categories SET name='Changed' WHERE id=?",category);
        assertThat(reports.series(today()).categories()).singleElement().satisfies(c->{assertThat(c.name()).isEqualTo("Shirts");assertThat(c.adjustedRevenue()).isEqualByComparingTo("0.02");});
    }
    @Test void codOperationsIgnorePeriodAndZaloPayAndSortOldestFirst() throws Exception {
        UUID old=order("CODOLD","PENDING","PENDING","COD",NOW.minusSeconds(40*86400),null,100000,0);
        order("CODNEW","PENDING","PENDING","COD",NOW.minusSeconds(60),null,100000,0);
        order("ZALOPAY","PENDING","PENDING","ZALOPAY",NOW.minusSeconds(80),null,100000,0);
        var operations=reports.operations();assertThat(operations.codPending().count()).isEqualTo(2);assertThat(operations.codPending().oldest().getFirst().id()).isEqualTo(old);
        mvc.perform(get("/v1/admin/orders").param("paymentMethod","COD").param("status","PENDING").header("Authorization",token(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2));
    }
    @Test void stockWarningsOnlyUseActiveProductsAndActiveSkus(){
        UUID variant=UUID.randomUUID();jdbc.update("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES (?,?,?,100000,'M','Black')",variant,product,variant.toString());
        jdbc.update("UPDATE inventory SET quantity=5,reserved_quantity=3,reorder_threshold=2 WHERE variant_id=?",variant);
        assertThat(reports.operations().stock().lowStockSkus()).isEqualTo(1);assertThat(reports.operations().stock().outOfStockSkus()).isZero();
        jdbc.update("UPDATE inventory SET reserved_quantity=5 WHERE variant_id=?",variant);assertThat(reports.operations().stock().outOfStockSkus()).isEqualTo(1);
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=?",product);assertThat(reports.operations().stock().outOfStockSkus()).isZero();
    }
    @Test void asOfExcludesLaterDeliveriesAndApprovalsAndLimitsGrowthWindow(){
        var laterCancellation=order("CANCEL-LATER","CANCELLED","PENDING","COD",NOW.minusSeconds(60),null,100000,0);
        jdbc.update("UPDATE orders SET updated_at=? WHERE id=?",ts(NOW.plusSeconds(1)),laterCancellation);
        order("LATER","DELIVERED","PAID","COD",NOW.minusSeconds(60),NOW.plusSeconds(1),100000,0);
        var previous=order("PREV","DELIVERED","PAID","COD",NOW.minusSeconds(2*86400),NOW.minusSeconds(86400),100000,0);
        approved(previous,NOW.plusSeconds(1));assertThat(reports.overview(today()).current().returnDeduction()).isZero();assertThat(reports.overview(today()).current().deliveredRevenue()).isZero();
        assertThat(reports.overview(today()).previous().deliveredRevenue()).isEqualByComparingTo("100000");
        assertThat(reports.overview(today()).current().cancellationRate()).isZero();
        assertThat(reports.series(today()).statuses()).noneMatch(s->s.label().equals("CANCELLED"));
        jdbc.update("UPDATE orders SET updated_at=? WHERE id=?",ts(NOW.minusSeconds(1)),laterCancellation);
        assertThat(reports.overview(today()).current().cancellationRate()).isEqualByComparingTo("50.00");
    }
    @Test void csvBomInjectionAndNumericNegativeArePreserved() throws Exception {
        var id=order("CSV","DELIVERED","PAID","COD",NOW.minusSeconds(60),NOW.minusSeconds(10),100000,0);line(id,10000000,true);
        jdbc.update("UPDATE order_items SET product_name_snapshot='=SUM(1,2)',category_name_snapshot='@formula' WHERE order_id=?",id);
        jdbc.update("UPDATE users SET full_name='  +cmd',email='-user@example.com' WHERE id=?",customer);
        byte[] csv=reports.export(today());assertThat(Arrays.copyOf(csv,3)).containsExactly((byte)0xef,(byte)0xbb,(byte)0xbf);
        String text=new String(csv,java.nio.charset.StandardCharsets.UTF_8);assertThat(text).contains("\"'=SUM(1,2)\"","\"'@formula\"","\"'  +cmd\"","\"'-user@example.com\"");
        mvc.perform(get("/v1/admin/dashboard/export").header("Authorization",token(admin))).andExpect(status().isOk()).andExpect(header().string("Content-Type","text/csv;charset=UTF-8"));
    }
    @Test void dashboardEndpointsRequireAdminValidateRangesAndReturnBoundedData() throws Exception {
        mvc.perform(get("/v1/admin/dashboard/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/admin/dashboard/overview").header("Authorization",token(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/dashboard/overview").param("range","custom").param("from","2024-01-01").param("to","2026-10-21").header("Authorization",token(admin))).andExpect(status().isBadRequest());
        for(String endpoint:List.of("operations","overview","series","top-products","top-customers","customers-overview","recent-orders"))mvc.perform(get("/v1/admin/dashboard/"+endpoint).header("Authorization",token(admin))).andExpect(status().isOk());
        assertThat(reports.series(new DashboardQuery("30days",null,null,NOW)).daily()).hasSize(30);
    }
    private String token(UUID id){return "Bearer "+jwt.issue(users.findById(id).orElseThrow());}
    private static Timestamp ts(Instant at){return Timestamp.from(at);}
}
