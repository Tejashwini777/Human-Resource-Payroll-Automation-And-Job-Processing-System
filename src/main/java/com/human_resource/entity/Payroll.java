
package com.human_resource.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "payroll")
public class Payroll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(name = "salary_month", nullable = false, length = 7)
    private String salaryMonth;

    @Column(name = "monthly_basic", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyBasic = BigDecimal.ZERO;

    @Column(name = "lop_amount", precision = 10, scale = 2)
    private BigDecimal lopAmount = BigDecimal.ZERO;

    @Column(name = "pf_amount", precision = 10, scale = 2)
    private BigDecimal pfAmount = BigDecimal.ZERO;

    @Column(name = "tax_amount", precision = 10, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "net_pay", nullable = false, precision = 10, scale = 2)
    private BigDecimal netPay = BigDecimal.ZERO;

    @Column(name = "payment_status", nullable = false, length = 20)
    private String paymentStatus = "GENERATED";

    @Column(name = "generated_date")
    private LocalDate generatedDate;

    @PrePersist
    protected void onCreate() {
        if (generatedDate == null) {
            generatedDate = LocalDate.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public String getSalaryMonth() {
        return salaryMonth;
    }

    public void setSalaryMonth(String salaryMonth) {
        this.salaryMonth = salaryMonth;
    }

    public BigDecimal getMonthlyBasic() {
        return monthlyBasic;
    }

    public void setMonthlyBasic(BigDecimal monthlyBasic) {
        this.monthlyBasic = monthlyBasic;
    }

    public BigDecimal getLopAmount() {
        return lopAmount;
    }

    public void setLopAmount(BigDecimal lopAmount) {
        this.lopAmount = lopAmount;
    }

    public BigDecimal getPfAmount() {
        return pfAmount;
    }

    public void setPfAmount(BigDecimal pfAmount) {
        this.pfAmount = pfAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public BigDecimal getNetPay() {
        return netPay;
    }

    public void setNetPay(BigDecimal netPay) {
        this.netPay = netPay;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public LocalDate getGeneratedDate() {
        return generatedDate;
    }

    public void setGeneratedDate(LocalDate generatedDate) {
        this.generatedDate = generatedDate;
    }
}
