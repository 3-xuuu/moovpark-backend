package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassKeyResponses;

import java.util.List;

/** Partner-side MoovPass key management — separate from staff-side MoovPassService. */
public interface MoovPassKeyService {

    /** Center-aware: CENTER sees all keys under hierarchy, PARTNER sees own. */
    List<MoovPassKeyResponses.KeySummary> listKeys(Integer partnerId);

    MoovPassKeyResponses.GenerateFormData getGenerateFormData(Integer partnerId);

    MoovPassKeyResponses.GenerateResult generateKeys(GenerateMoovPassRequest request, Integer partnerId);

    MoovPassKeyResponses.PrintKeyData getPrintKey(Integer keyId, Integer partnerId);

    List<MoovPassKeyResponses.PrintKeyData> getPrintKeys(List<Integer> keyIds, Integer partnerId);
}
