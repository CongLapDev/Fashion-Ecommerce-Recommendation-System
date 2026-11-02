package com.conglapdev.fashionecommerce.order.entity;

import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.order.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class OrderAllocationTest {
    @Test void fractionalCentsAreDistributedByUuidWithoutExceedingLineGross(){
        var order=new Order("QA",UUID.randomUUID(),new ShippingAddressSnapshot("A","0900000000","HCM","Q1",null,"Street"),ShippingMethod.STANDARD,new BigDecimal("0.03"),BigDecimal.ZERO,new BigDecimal("0.01"),new BigDecimal("0.02"),PaymentMethod.COD,null,null,Instant.now());
        for(int i=0;i<3;i++){order.addItem(new OrderItemSnapshot(UUID.randomUUID(),"Shirt","SKU",null,null,null,new BigDecimal("0.01"),1));ReflectionTestUtils.setField(order.getItems().get(i),"id",new UUID(0,i+1));}
        order.captureLineAllocations();
        assertThat(order.getItems().stream().map(OrderItem::getNetAmount).toList()).containsExactly(new BigDecimal("0.01"),new BigDecimal("0.01"),new BigDecimal("0.00"));
    }
}
