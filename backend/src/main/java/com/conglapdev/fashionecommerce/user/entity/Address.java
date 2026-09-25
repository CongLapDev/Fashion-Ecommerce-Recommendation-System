package com.conglapdev.fashionecommerce.user.entity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="addresses")
public class Address {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(optional=false,fetch=FetchType.LAZY) @JoinColumn(name="user_id") private User user;
 @Column(name="full_name",nullable=false,length=150) private String fullName;
 @Column(nullable=false,length=20) private String phone;
 @Column(nullable=false,length=100) private String province;
 @Column(nullable=false,length=100) private String district;
 @Column(length=100) private String ward;
 @Column(nullable=false) private String street;
 @Column(name="is_default",nullable=false) private boolean defaultAddress;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected Address(){}
 public Address(User u,String n,String p,String province,String district,String ward,String street,boolean d){user=u;update(n,p,province,district,ward,street,d);createdAt=Instant.now();}
 @PrePersist @PreUpdate void timestamp(){updatedAt=Instant.now();if(createdAt==null)createdAt=updatedAt;}
 public void update(String n,String p,String province,String district,String ward,String street,boolean d){fullName=n;phone=p;this.province=province;this.district=district;this.ward=ward;this.street=street;defaultAddress=d;}
 public void setDefault(boolean d){defaultAddress=d;}
 public UUID getId(){return id;} public String getFullName(){return fullName;} public String getPhone(){return phone;} public String getProvince(){return province;} public String getDistrict(){return district;} public String getWard(){return ward;} public String getStreet(){return street;} public boolean isDefaultAddress(){return defaultAddress;}
}
