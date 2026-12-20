package tech.kayys.numou.content.application;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LocaleFallbackPolicyTest {
    private final LocaleFallbackPolicy policy = new LocaleFallbackPolicy();
    @Test void ordersExactParentAndSiteDefaultWithoutDuplicates() {
        assertEquals(java.util.List.of("id-id","id","en-us"),policy.candidates("id-ID","en-US"));
    }
    @Test void normalizesUnderscoresAndLocaleCase() {
        assertEquals(java.util.List.of("zh-hant-tw","zh-hant","zh","en"),policy.candidates("ZH_Hant_TW","en"));
    }
    @Test void rejectsMalformedLocaleTags() {
        assertThrows(IllegalArgumentException.class,()->policy.candidates("id--ID","en"));
        assertThrows(IllegalArgumentException.class,()->policy.candidates("","en"));
    }
}
