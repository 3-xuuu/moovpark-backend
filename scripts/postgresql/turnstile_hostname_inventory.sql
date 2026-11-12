-- Read-only. Run against production before moving tenant actions to ENFORCE (plan task T15).
-- Turnstile authorises a configured hostname AND its subdomains, so list each custom domain once,
-- then group them into widgets of at most 10 hostnames (Turnstile Free limit).
-- Review the list by hand: "www.example.com" and "example.com" need only "example.com".

-- 1) Every custom domain that can serve a public form now or soon.
SELECT custom_domain AS hostname,
       custom_domain_status AS status,
       slug
FROM partners
WHERE custom_domain IS NOT NULL
  AND custom_domain <> ''
  AND custom_domain_status IN ('ACTIVE', 'PENDING_VERIFICATION', 'VERIFYING_DNS')
ORDER BY custom_domain;

-- 2) How many hostnames before any de-duplication (divide by 10 for the minimum number of widgets).
SELECT COUNT(*) AS custom_hostnames
FROM partners
WHERE custom_domain IS NOT NULL
  AND custom_domain <> ''
  AND custom_domain_status IN ('ACTIVE', 'PENDING_VERIFICATION', 'VERIFYING_DNS');
