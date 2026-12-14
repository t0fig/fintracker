export type PrivacyNotice = {
  controller: string;
  contact: string;
  processors: string;
  logDays: number;
  authority: string;
};

type PrivacySettings = {
  controller?: string;
  contact?: string;
  processors?: string;
  logDays?: string;
  authority?: string;
};

export const privacyNotice = (settings: PrivacySettings): PrivacyNotice | null => {
  const controller = settings.controller?.trim() ?? "";
  const contact = settings.contact?.trim() ?? "";
  const processors = settings.processors?.trim() ?? "";
  const days = settings.logDays?.trim() ?? "";
  if (!controller || !contact || !processors || !/^[1-9]\d*$/.test(days)) return null;
  return {
    controller,
    contact,
    processors,
    logDays: Number(days),
    authority: settings.authority?.trim() ?? ""
  };
};
