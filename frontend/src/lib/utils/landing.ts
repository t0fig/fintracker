export type LandingActions = {
  primary: "start" | "demo" | "signin";
  demo: "primary" | "secondary" | "hidden";
};

export const landingActions = ({
  registrationOpen,
  demoEnabled
}: {
  registrationOpen: boolean;
  demoEnabled: boolean;
}): LandingActions => {
  if (registrationOpen) return { primary: "start", demo: demoEnabled ? "secondary" : "hidden" };
  return demoEnabled ? { primary: "demo", demo: "primary" } : { primary: "signin", demo: "hidden" };
};

// env.ts allows only "true", "false" or unset, the values Keycloak's realm
// import was shown to read the same way.
export const registrationOpen = (value: string | undefined): boolean => value !== "false";
