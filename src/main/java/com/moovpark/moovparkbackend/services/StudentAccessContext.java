package com.moovpark.moovparkbackend.services;

/**
 * Explicit caller context for student operations.
 *
 * <p>Branch delegation applies to the PARTNER owner account, not to operational
 * staff such as SALES/RECEPTION attached to that branch. Keeping this flag next
 * to the partner id prevents the service from inferring a person's role from
 * the tenant node alone.</p>
 */
public record StudentAccessContext(
        Integer partnerId,
        boolean requiresBranchDelegation
) {
}
