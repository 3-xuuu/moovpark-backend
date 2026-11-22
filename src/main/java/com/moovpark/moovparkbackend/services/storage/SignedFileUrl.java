package com.moovpark.moovparkbackend.services.storage;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * TC-M-09: put on a response field that holds a stored file URL. Private files are written to the
 * JSON as a short-lived signed URL; public files and non-storage values are written unchanged.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@JacksonAnnotationsInside
@JsonSerialize(using = SignedFileUrlSerializer.class)
public @interface SignedFileUrl {
}
