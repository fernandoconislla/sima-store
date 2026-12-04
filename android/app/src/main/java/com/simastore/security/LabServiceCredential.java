package com.simastore.security;

/**
 * OWASP Mobile M1 educational defect: a reusable service credential is embedded
 * directly in the distributed APK. NEVER use this pattern for real credentials.
 * Independent of customer JWTs and the M10 encryption phrase.
 */
public final class LabServiceCredential {
    public static final String LICENSE_VALIDATOR_API_KEY = "SIMA_LICENSE_VALIDATOR_KEY";

    private LabServiceCredential() { }
}
