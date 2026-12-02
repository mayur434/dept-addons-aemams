package com.dept.addons.core.audit.web;

import static com.dept.addons.core.audit.web.ApiFixture.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dept.addons.core.audit.AuditStatus;
import com.google.gson.JsonObject;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(AemContextExtension.class)
class AuditApiSwitchedOffTest {

    private final AemContext context = new AemContext();

    @Test
    void theStepsToSwitchItOnFitThePlatformAndAreForAdministrators() {
        ApiFixture api = new ApiFixture(context);
        api.start("false");
        JsonObject admin = json(api.call("GET", "context"));
        assertFalse(admin.get("enabled").getAsBoolean());
        assertTrue(admin.getAsJsonArray("steps").toString().contains(AuditStatus.CONFIGURATION), admin.toString());
        assertFalse(admin.toString().toLowerCase().contains("environment variable"), admin.toString());
        api.roles(false, false, true);
        assertFalse(json(api.call("GET", "context")).has("steps"));
        assertEquals(200, api.call("GET", "runs").getStatus());
        assertFalse(json(api.call("GET", "runs")).has("runs"));
    }
}
