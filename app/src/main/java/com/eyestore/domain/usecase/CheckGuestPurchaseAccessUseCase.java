package com.eyestore.domain.usecase;

import com.eyestore.core.constants.RoleConstants;

public class CheckGuestPurchaseAccessUseCase {
    public static final String GUEST_PROMPT_MESSAGE =
            "Vui lòng đăng nhập hoặc đăng ký để tiếp tục mua hàng và thanh toán.";

    public Result checkAccess(boolean loggedIn, String primaryRole) {
        if (!loggedIn || RoleConstants.GUEST.equals(primaryRole)) {
            return new Result(false, GUEST_PROMPT_MESSAGE);
        }
        return new Result(true, "");
    }

    public static class Result {
        public final boolean allowed;
        public final String message;

        public Result(boolean allowed, String message) {
            this.allowed = allowed;
            this.message = message;
        }
    }
}
