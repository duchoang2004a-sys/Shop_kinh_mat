package com.eyestore;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.eyestore.core.constants.ApiConstants;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.PendingPurchaseIntent;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

@RunWith(AndroidJUnit4.class)
public class GuestGateInstrumentedTest {

    @Test
    public void guestPendingPurchaseIntent_persistsAcrossSession() {
        Context context = ApplicationProvider.getApplicationContext();
        SessionManager session = SessionManager.getInstance(context);
        session.clearSession();

        assertFalse(session.isLoggedIn());
        session.savePendingPurchaseIntent(
                new PendingPurchaseIntent("P001", 2, ApiConstants.ACTION_BUY_NOW, "Tròng chuẩn"));
        PendingPurchaseIntent restored = session.consumePendingPurchaseIntent();

        assertNotNull(restored);
        assertEquals("P001", restored.getProductId());
        assertEquals(2, restored.getQuantity());
        assertEquals(ApiConstants.ACTION_BUY_NOW, restored.getAction());
    }
}
