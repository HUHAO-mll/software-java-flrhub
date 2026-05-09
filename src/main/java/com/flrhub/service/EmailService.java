package com.flrhub.service;

public interface EmailService {
    void sendB2bRegistrationEmail(String to, String firstName, String lastName, String type);
}
