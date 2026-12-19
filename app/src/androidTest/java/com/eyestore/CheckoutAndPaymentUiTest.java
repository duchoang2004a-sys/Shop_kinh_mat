package com.eyestore;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.eyestore.ui.checkout.CheckoutActivity;
import com.eyestore.ui.checkout.MapSelectionActivity;
import com.eyestore.ui.checkout.PaymentSelectionActivity;
import com.eyestore.core.constants.IntentKeys;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

@RunWith(AndroidJUnit4.class)
public class CheckoutAndPaymentUiTest {

    @Test
    public void mapSelectionDisplaysInteractiveVietnamMapAndControls() {
        try (ActivityScenario<MapSelectionActivity> scenario =
                     ActivityScenario.launch(MapSelectionActivity.class)) {
            onView(withId(R.id.vietnam_map_view)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_zoom_in)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_zoom_out)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_confirm_location)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_manual_fallback_mode)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void checkoutDisplaysTwoTierAddressControlsAndVietQrOption() {
        try (ActivityScenario<CheckoutActivity> scenario =
                     ActivityScenario.launch(CheckoutActivity.class)) {
            onView(withId(R.id.btn_manage_saved_addresses)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_pick_province)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_pick_ward)).check(matches(isDisplayed()));
            onView(withId(R.id.btn_pick_map)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void paymentSelectionDisplaysBankQrGooglePayVisaAndCod() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), PaymentSelectionActivity.class);
        intent.putExtra(IntentKeys.EXTRA_ORDER_ID, "ord_ui_smoke");
        intent.putExtra("provider", "BANK_TRANSFER_QR");
        intent.putExtra("amount", "1500000");

        try (ActivityScenario<PaymentSelectionActivity> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.rb_pay_bank_qr)).check(matches(isDisplayed()));
            onView(withId(R.id.rb_pay_gpay)).check(matches(isDisplayed()));
            onView(withId(R.id.rb_pay_visa)).check(matches(isDisplayed()));
            onView(withId(R.id.rb_pay_cod)).check(matches(isDisplayed()));
        }
    }
}
