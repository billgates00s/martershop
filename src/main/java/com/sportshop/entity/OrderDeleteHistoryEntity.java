package com.sportshop.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.Date;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "order_delete_history")
public class OrderDeleteHistoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id")
    private String orderId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "amount")
    private Long amount;

    @Column(name = "price")
    private Long price;

    @Column(name = "discount")
    private Long discount;

    @Column(name = "dimensions")
    private String dimensions;

    @Column(name = "color")
    private String color;

    @Column(name = "material")
    private String material;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "phone")
    private String phone;

    @Column(name = "status_name")
    private String statusName;

    @Column(name = "order_created_date")
    private Date orderCreatedDate;

    @Column(name = "order_updated_date")
    private Date orderUpdatedDate;

    @Column(name = "deleted_date")
    private Date deletedDate;

    @PrePersist
    protected void onDeleted() {
        deletedDate = new Date();
    }
}
