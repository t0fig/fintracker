import { describe, expect, it } from "vitest";
import { landingActions, registrationOpen } from "#lib/utils/landing.ts";

describe("landingActions", () => {
  it("leads with getting started while anyone can register", () => {
    expect(landingActions({ registrationOpen: true, demoEnabled: true })).toEqual({
      primary: "start",
      demo: "secondary"
    });
  });

  it("leads with the demo once registration is closed", () => {
    expect(landingActions({ registrationOpen: false, demoEnabled: true })).toEqual({
      primary: "demo",
      demo: "primary"
    });
  });

  it("falls back to signing in when there is neither registration nor a demo", () => {
    expect(landingActions({ registrationOpen: false, demoEnabled: false })).toEqual({
      primary: "signin",
      demo: "hidden"
    });
  });

  it("hides the demo when it is not configured", () => {
    expect(landingActions({ registrationOpen: true, demoEnabled: false })).toEqual({
      primary: "start",
      demo: "hidden"
    });
  });
});

describe("registrationOpen", () => {
  it("is open unless the setting says false, as Keycloak's realm import reads it", () => {
    expect(registrationOpen(undefined)).toBe(true);
    expect(registrationOpen("")).toBe(true);
    expect(registrationOpen("true")).toBe(true);
    expect(registrationOpen("false")).toBe(false);
  });
});
