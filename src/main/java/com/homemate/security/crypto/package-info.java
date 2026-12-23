/**
 * Field-level encryption API (ADR-018, architecture section 7.1). The only way any module encrypts, decrypts or
 * blind-indexes data. Implementations live in the internal sub-package; no other code may use crypto or KMS APIs.
 */
@NamedInterface("crypto")
package com.homemate.security.crypto;

import org.springframework.modulith.NamedInterface;
