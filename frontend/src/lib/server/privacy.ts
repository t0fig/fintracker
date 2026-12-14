import {
  PRIVACY_AUTHORITY,
  PRIVACY_CONTACT,
  PRIVACY_CONTROLLER,
  PRIVACY_LOG_DAYS,
  PRIVACY_PROCESSORS
} from "$app/env/private";
import { privacyNotice } from "#lib/utils/privacy.ts";

export const configuredPrivacyNotice = () =>
  privacyNotice({
    controller: PRIVACY_CONTROLLER,
    contact: PRIVACY_CONTACT,
    processors: PRIVACY_PROCESSORS,
    logDays: PRIVACY_LOG_DAYS,
    authority: PRIVACY_AUTHORITY
  });
