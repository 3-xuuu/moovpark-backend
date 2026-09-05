# Portal ROI + DocuSign runbook

## ROI assumptions

Migration `V20260905_04__portal_roi_and_docusign.sql` seeds version 1 for
STANDARD, FLAGSHIP, RESORT and the Franchise software model. Seeded rows are
deliberately unapproved and the portal labels their output as discussion-only.

Finance should insert a new version instead of editing a version already used
by a saved scenario. After review, mark only the reviewed row:

```sql
UPDATE portal_roi_assumption_sets
SET approved_by = 'finance@example.com', approved_at = CURRENT_TIMESTAMP
WHERE id = :reviewed_id;
```

Saved `portal_roi_scenarios` contain both the input and result JSON snapshots,
so later assumption changes do not rewrite an investor's Deal Room history.

## DocuSign sandbox

Set these backend environment variables:

```text
DOCUSIGN_ENABLED=true
DOCUSIGN_INTEGRATION_KEY=
DOCUSIGN_USER_ID=
DOCUSIGN_ACCOUNT_ID=
DOCUSIGN_PRIVATE_KEY=
DOCUSIGN_OAUTH_HOST=account-d.docusign.com
DOCUSIGN_API_BASE_URL=https://demo.docusign.net/restapi
DOCUSIGN_PORTAL_RETURN_URL=https://portal.example.com/dashboard?docusign=return
DOCUSIGN_WEBHOOK_URL=https://api.example.com/api/portal/docusign/webhook
DOCUSIGN_WEBHOOK_HMAC_SECRET=
DOCUSIGN_MOOVPARK_SIGNER_NAME=
DOCUSIGN_MOOVPARK_SIGNER_EMAIL=
```

The RSA key must be PKCS#8 PEM. It may be supplied with real newlines or `\n`.
Grant the integration user JWT consent for scopes `signature impersonation`
before starting an envelope. Configure the same HMAC secret in DocuSign
Connect; unsigned or incorrectly signed webhook requests receive HTTP 401.

The portal uses DocuSign only when every required setting is present. Otherwise
the existing internal two-party signature remains available. Test the full
sequence in Demo before changing OAuth/API hosts to production:

1. Investor opens and reads the contract.
2. **Sign contract** opens the embedded recipient view.
3. Investor signs; the configured MoovPark signer receives routing order 2.
4. Connect sends `envelope-completed` and the backend advances the journey.
5. Download returns DocuSign's combined completed PDF.

Do not treat the browser return URL as proof of completion. Only the verified
Connect webhook updates the contract status.
