
package com.human_resource.controller;

import com.human_resource.dto.SignupRequest;
import com.human_resource.service.EmployeeService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class SignUpController {

    private final EmployeeService employeeService;

    public SignUpController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    // Default signup redirects to candidate registration
    @GetMapping("/signup")
    public String defaultSignup() {
        return "redirect:/candidate-register";
    }

    // Candidate registration page
    @GetMapping("/candidate-register")
    public String showCandidateRegister(Model model) {
        model.addAttribute("signupRequest", new SignupRequest());
        return "candidate_signup";
    }

    // Process candidate registration
    @PostMapping("/candidate-register")
    public String processCandidateRegister(
            @ModelAttribute SignupRequest signupRequest,
            Model model) {

        try {
            employeeService.registerCandidate(signupRequest);
            return "redirect:/login?registered";

        } catch (IllegalArgumentException ex) {
            model.addAttribute("signupRequest", signupRequest);
            model.addAttribute("errorMessage", ex.getMessage());
            return "candidate_signup";
        }
    }

    // Employee registration page
    @GetMapping("/employee-register")
    public String showEmployeeRegister(Model model) {
        model.addAttribute("signupRequest", new SignupRequest());
        return "employee_signup";
    }

    // Process employee registration
    @PostMapping("/employee-register")
    public String processEmployeeRegister(
            @ModelAttribute SignupRequest signupRequest,
            Model model) {

        try {
            employeeService.registerEmployeeRequest(signupRequest);
            return "redirect:/login?pending_approval";

        } catch (IllegalArgumentException ex) {
            model.addAttribute("signupRequest", signupRequest);
            model.addAttribute("errorMessage", ex.getMessage());
            return "employee_signup";
        }
    }
}
