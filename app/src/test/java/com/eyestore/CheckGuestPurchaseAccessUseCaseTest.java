package com.eyestore;

import com.eyestore.core.constants.RoleConstants;
import com.eyestore.domain.usecase.CheckGuestPurchaseAccessUseCase;
import org.junit.Test;
import static org.junit.Assert.*;

public class CheckGuestPurchaseAccessUseCaseTest {
    private final CheckGuestPurchaseAccessUseCase useCase = new CheckGuestPurchaseAccessUseCase();

    @Test
    public void guestIsBlockedWithExpectedVietnamesePrompt() {
        CheckGuestPurchaseAccessUseCase.Result res = useCase.checkAccess(false, RoleConstants.GUEST);
        assertFalse(res.allowed);
        assertEquals(CheckGuestPurchaseAccessUseCase.GUEST_PROMPT_MESSAGE, res.message);
    }

    @Test
    public void authenticatedCustomerIsAllowed() {
        CheckGuestPurchaseAccessUseCase.Result res = useCase.checkAccess(true, RoleConstants.CUSTOMER);
        assertTrue(res.allowed);
    }
}
