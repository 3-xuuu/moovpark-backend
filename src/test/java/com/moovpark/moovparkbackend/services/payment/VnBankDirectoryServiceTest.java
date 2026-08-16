package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.VnBankResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Mock RestTemplate — KHONG goi VietQR API that trong test suite (flaky/cham/
 * phu thuoc mang). JSON mau lay tu response THAT cua api.vietqr.io/v2/banks
 * (curl truc tiep 2026-08-16), khong bia field.
 */
class VnBankDirectoryServiceTest {

    private RestTemplate restTemplate;
    private VnBankDirectoryService service;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        service = new VnBankDirectoryService(restTemplate);
    }

    @Test
    void mapsFields_andFiltersOutBanksWithoutTransferSupport() throws Exception {
        String json = """
            {
              "code": "00",
              "desc": "Get Bank list successful! Total 2 banks",
              "data": [
                {"id":17,"name":"Ngan hang TMCP Cong thuong Viet Nam","code":"ICB","bin":"970415",
                 "shortName":"VietinBank","logo":"https://cdn.vietqr.io/img/ICB.png",
                 "transferSupported":1,"lookupSupported":1},
                {"id":99,"name":"Ngan hang khong ho tro chuyen khoan","code":"XXX","bin":"999999",
                 "shortName":"XBank","logo":"https://cdn.vietqr.io/img/XXX.png",
                 "transferSupported":0,"lookupSupported":0}
              ]
            }
            """;
        when(restTemplate.getForObject(anyString(), eq(JsonNode.class))).thenReturn(parse(json));

        List<VnBankResponse> banks = service.listBanks();

        assertThat(banks).hasSize(1);
        VnBankResponse vietinbank = banks.get(0);
        assertThat(vietinbank.bin()).isEqualTo("970415");
        assertThat(vietinbank.code()).isEqualTo("ICB");
        assertThat(vietinbank.shortName()).isEqualTo("VietinBank");
        assertThat(vietinbank.logoUrl()).isEqualTo("https://cdn.vietqr.io/img/ICB.png");
    }

    @Test
    void sortsByShortName_apiOrderIsNotAlphabetical() throws Exception {
        // Thu tu API that KHONG alphabet (ICB, VCB, BIDV...) — xem comment
        // VnBankDirectoryService.listBanks(). Mo phong dung thu tu do.
        String json = """
            {
              "code": "00",
              "data": [
                {"bin":"970415","code":"ICB","name":"a","shortName":"VietinBank","logo":"x","transferSupported":1},
                {"bin":"970436","code":"VCB","name":"b","shortName":"Vietcombank","logo":"x","transferSupported":1},
                {"bin":"970418","code":"BIDV","name":"c","shortName":"BIDV","logo":"x","transferSupported":1}
              ]
            }
            """;
        when(restTemplate.getForObject(anyString(), eq(JsonNode.class))).thenReturn(parse(json));

        List<VnBankResponse> banks = service.listBanks();

        assertThat(banks).extracting(VnBankResponse::shortName)
                .containsExactly("BIDV", "Vietcombank", "VietinBank");
    }

    @Test
    void throws_whenResponseNull() {
        when(restTemplate.getForObject(anyString(), eq(JsonNode.class))).thenReturn(null);

        assertThatThrownBy(() -> service.listBanks()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void throws_whenNoDataField() throws Exception {
        when(restTemplate.getForObject(anyString(), eq(JsonNode.class)))
                .thenReturn(parse("{\"code\":\"99\",\"desc\":\"error\"}"));

        assertThatThrownBy(() -> service.listBanks()).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void returnsEmptyList_whenDataIsEmptyArray() throws Exception {
        when(restTemplate.getForObject(anyString(), eq(JsonNode.class)))
                .thenReturn(parse("{\"code\":\"00\",\"data\":[]}"));

        assertThat(service.listBanks()).isEmpty();
    }

    private JsonNode parse(String json) throws Exception {
        return new ObjectMapper().readTree(json);
    }
}
