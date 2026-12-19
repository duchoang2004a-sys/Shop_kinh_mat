package com.eyestore.data.model;

import java.util.List;

public class UserDto {
    public String id;
    public String fullName;
    public String email;
    public String phone;
    public String status;
    public List<String> roles;
    public boolean emailVerified;
    public String createdAt;

    public static class AuthPayload {
        public UserDto user;
        public String accessToken;
        public String refreshToken;
    }
}
