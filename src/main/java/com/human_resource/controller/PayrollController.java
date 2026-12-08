
package com.human_resource.controller;

import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.entity.Payroll;
import com.human_resource.repository.EmployeeRepository;
import com.human_resource.service.PayrollService;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;
import java.util.List;

@Controller
public class PayrollController {

    private final PayrollService payrollService;
    private final EmployeeRepository employeeRepository;

    public PayrollController(
            PayrollService payrollService,
            EmployeeRepository employeeRepository) {

        this.payrollService = payrollService;
        this.employeeRepository = employeeRepository;
    }

    // =====================================================
    // CHECK HR ACCESS
    // =====================================================

    private Employee getHRUser(Principal principal) {

        if (principal == null) {
            throw new IllegalArgumentException("Please log in first.");
        }

        Employee employee = employeeRepository.findByEmail(
                principal.getName().trim().toLowerCase()
        ).orElseThrow(() ->
                new IllegalArgumentException("User not found.")
        );

        if (employee.getDesignation() != Designation.HR) {
            throw new IllegalArgumentException(
                    "Only HR can access payroll management."
            );
        }

        return employee;
    }

    // =====================================================
    // GENERATE AUTOMATIC MONTHLY PAYROLL
    // =====================================================

    @PostMapping("/admin/payroll/generate")
    public String generatePayroll(
            @RequestParam("salaryMonth") String salaryMonth,
            Principal principal,
            RedirectAttributes ra) {

        try {

            getHRUser(principal);

            List<Payroll> generatedPayrolls =
                    payrollService.generateMonthlyPayroll(salaryMonth);

            if (generatedPayrolls.isEmpty()) {

                ra.addFlashAttribute(
                        "warningMessage",
                        "No new payroll records were generated. "
                                + "Payroll may already exist for all eligible employees."
                );

            } else {

                ra.addFlashAttribute(
                        "successMessage",
                        generatedPayrolls.size()
                                + " employee payroll records generated successfully for "
                                + salaryMonth + "."
                );
            }

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Payroll generation failed: " + e.getMessage()
            );
        }

        return "redirect:/dashboard#section-payroll";
    }

    // =====================================================
    // MARK PAYROLL AS PAID
    // =====================================================

    @PostMapping("/admin/payroll/mark-paid/{id}")
    public String markPayrollAsPaid(
            @PathVariable("id") Long id,
            Principal principal,
            RedirectAttributes ra) {

        try {

            getHRUser(principal);

            payrollService.markAsPaid(id);

            ra.addFlashAttribute(
                    "successMessage",
                    "Payroll marked as PAID successfully."
            );

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not update payment status: " + e.getMessage()
            );
        }

        return "redirect:/dashboard#section-payroll";
    }
    
    
 // =====================================================
 // VIEW PAYSLIP IN BROWSER
 // =====================================================

 @GetMapping("/payroll/payslip/{id}/view")
 public String viewPayslip(
         @PathVariable("id") Long id,
         Principal principal,
         Model model) {

     if (principal == null) {
         throw new IllegalArgumentException("Please log in first.");
     }

     Employee loggedInEmployee = employeeRepository.findByEmail(
             principal.getName().trim().toLowerCase()
     ).orElseThrow(() ->
             new IllegalArgumentException("User not found.")
     );

     Payroll payroll = payrollService.getPayrollById(id);

     Employee payrollEmployee = payroll.getEmployee();

     // HR can view every payslip.
     // Other employees can view only their own payslip.
     if (loggedInEmployee.getDesignation() != Designation.HR
             && !loggedInEmployee.getId().equals(payrollEmployee.getId())) {

         throw new IllegalArgumentException(
                 "You are not allowed to view another employee's payslip."
         );
     }

     model.addAttribute("payroll", payroll);
     model.addAttribute("payrollEmployee", payrollEmployee);

     return "payslip";
 }

    // =====================================================
    // DOWNLOAD PAYSLIP PDF
    // =====================================================

    @GetMapping("/payroll/payslip/{id}/pdf")
    public void downloadPayslip(
            @PathVariable("id") Long id,
            Principal principal,
            HttpServletResponse response)
            throws IOException, DocumentException {

        if (principal == null) {
            throw new IllegalArgumentException("Please log in first.");
        }

        // Get currently logged-in employee
        Employee loggedInEmployee = employeeRepository.findByEmail(
                principal.getName().trim().toLowerCase()
        ).orElseThrow(() ->
                new IllegalArgumentException("User not found.")
        );

        // Find payroll record
        Payroll payroll = payrollService.getPayrollById(id);

        Employee payrollEmployee = payroll.getEmployee();

        // HR can download any employee's payslip.
        // Other employees can download only their own payslip.
        if (loggedInEmployee.getDesignation() != Designation.HR
                && !loggedInEmployee.getId().equals(payrollEmployee.getId())) {

            throw new IllegalArgumentException(
                    "You are not allowed to download another employee's payslip."
            );
        }

        // Set PDF response
        response.setContentType("application/pdf");

        response.setHeader(
                "Content-Disposition",
                "attachment; filename=Payslip-"
                        + payrollEmployee.getEmpCode()
                        + "-" + payroll.getSalaryMonth() + ".pdf"
        );

        // Create PDF
        Document document = new Document();

        PdfWriter.getInstance(document, response.getOutputStream());

        document.open();

        Font titleFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 18
        );

        Font headingFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 12
        );

        Font normalFont = FontFactory.getFont(
                FontFactory.HELVETICA, 11
        );

        Paragraph title = new Paragraph(
                "PEOPLESYNC HRMS - PAYSLIP",
                titleFont
        );

        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(20);

        document.add(title);

        // Employee details
        document.add(new Paragraph("EMPLOYEE DETAILS", headingFont));
        document.add(new Paragraph(" "));

        PdfPTable employeeTable = new PdfPTable(2);
        employeeTable.setWidthPercentage(100);

        employeeTable.addCell(new Phrase("Employee Code", headingFont));
        employeeTable.addCell(new Phrase(
                payrollEmployee.getEmpCode(), normalFont
        ));

        employeeTable.addCell(new Phrase("Employee Name", headingFont));
        employeeTable.addCell(new Phrase(
                payrollEmployee.getFirstName() + " "
                        + payrollEmployee.getLastName(),
                normalFont
        ));

        employeeTable.addCell(new Phrase("Email", headingFont));
        employeeTable.addCell(new Phrase(
                payrollEmployee.getEmail(), normalFont
        ));

        employeeTable.addCell(new Phrase("Department", headingFont));
        employeeTable.addCell(new Phrase(
                String.valueOf(payrollEmployee.getDepartment()), normalFont
        ));

        employeeTable.addCell(new Phrase("Designation", headingFont));
        employeeTable.addCell(new Phrase(
                String.valueOf(payrollEmployee.getDesignation()), normalFont
        ));

        document.add(employeeTable);

        document.add(new Paragraph(" "));
        document.add(new Paragraph("SALARY DETAILS", headingFont));
        document.add(new Paragraph(" "));

        // Salary details
        PdfPTable salaryTable = new PdfPTable(2);
        salaryTable.setWidthPercentage(100);

        salaryTable.addCell(new Phrase("Description", headingFont));
        salaryTable.addCell(new Phrase("Amount (INR)", headingFont));

        salaryTable.addCell("Monthly Basic");
        salaryTable.addCell(payroll.getMonthlyBasic().toString());

        salaryTable.addCell("Loss of Pay (LOP)");
        salaryTable.addCell(payroll.getLopAmount().toString());

        salaryTable.addCell("Provident Fund (PF)");
        salaryTable.addCell(payroll.getPfAmount().toString());

        salaryTable.addCell("Tax");
        salaryTable.addCell(payroll.getTaxAmount().toString());

        salaryTable.addCell(new Phrase("NET PAY", headingFont));
        salaryTable.addCell(new Phrase(
                "INR " + payroll.getNetPay(), headingFont
        ));

        document.add(salaryTable);

        document.add(new Paragraph(" "));
        document.add(new Paragraph(
                "Salary Month: " + payroll.getSalaryMonth(),
                normalFont
        ));

        document.add(new Paragraph(
                "Payment Status: " + payroll.getPaymentStatus(),
                normalFont
        ));

        document.add(new Paragraph(
                "Generated Date: " + payroll.getGeneratedDate(),
                normalFont
        ));

        document.add(new Paragraph(" "));
        document.add(new Paragraph(
                "This is a system-generated payslip.",
                normalFont
        ));

        document.close();
    }
}
