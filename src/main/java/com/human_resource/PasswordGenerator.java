
package com.human_resource;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordGenerator {

    public static void main(String[] args) {

        BCryptPasswordEncoder encoder =
                new BCryptPasswordEncoder();

        String encodedPassword = encoder.encode("ash@123");

        System.out.println("Encoded Password:");
        System.out.println(encodedPassword);
    }
}
