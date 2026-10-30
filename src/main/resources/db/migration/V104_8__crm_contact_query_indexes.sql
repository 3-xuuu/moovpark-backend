-- CRM contact list always sorts by updated_at DESC and commonly filters by stage, source, or owner.
-- Additive only: old application versions remain compatible and no data is rewritten.
CREATE INDEX idx_crm_contacts_updated ON crm_contacts (updated_at DESC);
CREATE INDEX idx_crm_contacts_stage_updated ON crm_contacts (stage, updated_at DESC);
CREATE INDEX idx_crm_contacts_source_updated ON crm_contacts (source, updated_at DESC);
CREATE INDEX idx_crm_contacts_owner_updated ON crm_contacts (owner_user_id, updated_at DESC);
CREATE INDEX idx_crm_contacts_owner_follow_up ON crm_contacts (owner_user_id, next_follow_up_at)
    WHERE next_follow_up_at IS NOT NULL;
