package com.moovpark.moovparkbackend.services.storage;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;

import java.io.IOException;

public class SignedFileUrlSerializer extends StdSerializer<String> {

    public SignedFileUrlSerializer() {
        super(String.class);
    }

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider provider) throws IOException {
        StorageUrlSigner signer = StorageUrlSigner.current();
        gen.writeString(signer == null ? value : signer.sign(value));
    }
}
