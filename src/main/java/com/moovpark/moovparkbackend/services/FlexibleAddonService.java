package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.CatalogItem;
import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.EntitlementView;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;

import java.util.Collection;
import java.util.List;

public interface FlexibleAddonService {
    List<CatalogItem> getCatalog();
    List<EntitlementView> getEntitlements(Integer callerPartnerId);
    EntitlementView activateTalentTrial(Integer callerPartnerId, boolean renewalTermsAccepted, String termsVersion);
    EntitlementView cancelAtPeriodEnd(Integer callerPartnerId, FlexibleAddonCode code);
    boolean hasEntitlement(Integer callerPartnerId, FlexibleAddonCode code);
    void assertEntitled(Integer callerPartnerId, FlexibleAddonCode code);
    void assertTalentTermsAccepted(boolean accepted, String termsVersion);
    void assertPaidCheckoutAllowed(Partner partner, FlexibleAddonCode code);
    void fulfillPaidAddon(InvoiceSubscription invoice);
    void fulfillBundledAddons(Integer rootPartnerId, Collection<FlexibleAddonCode> codes,
                               int paidMonths, boolean talentTermsAccepted, String termsVersion);
}
