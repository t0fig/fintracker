import { describe, expect, it, vi } from "vitest";
import { z } from "zod";
import {
  failed,
  formValues,
  invalid,
  loadOrFail,
  submit,
  UNREACHABLE
} from "#lib/utils/actions.ts";
import { ApiError } from "#lib/utils/apiError.ts";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("formValues", () => {
  it("keeps repeated keys as arrays and single keys as strings", () => {
    expect(
      formValues(
        form([
          ["name", "coffee"],
          ["tags", "food"],
          ["tags", "work"]
        ])
      )
    ).toEqual({ name: "coffee", tags: ["food", "work"] });
  });

  it("never sends a password or a file back", () => {
    const data = form([
      ["name", "x"],
      ["password", "secret"]
    ]);
    data.append("file", new File(["a,b"], "export.csv"));

    expect(formValues(data)).toEqual({ name: "x" });
  });
});

describe("invalid", () => {
  it("fails with 400, each message with its field, and the input", () => {
    const input = form([["name", ""]]);
    const result = z
      .object({ name: z.string().min(1, "Name is required!") })
      .safeParse({ name: "" });

    expect(invalid(input, result.error!.issues)).toMatchObject({
      status: 400,
      data: { data: { name: "" }, errors: [{ field: "name", message: "Name is required!" }] }
    });
  });
});

describe("failed", () => {
  it("passes an API rejection on with its status and message", () => {
    expect(failed(form([]), new ApiError(400, "Minimum is above maximum!"))).toMatchObject({
      status: 400,
      data: { errorMsg: "Minimum is above maximum!" }
    });
  });

  it("reports an unreachable API as 502", () => {
    vi.spyOn(console, "error").mockImplementation(() => {});

    expect(failed(form([]), new TypeError("fetch failed"))).toMatchObject({
      status: 502,
      data: { errorMsg: UNREACHABLE }
    });
  });
});

describe("submit", () => {
  const input = form([["name", "x".repeat(300)]]);

  it("returns the success message when the API accepts", async () => {
    await expect(
      submit(input, async () => new Response(null, { status: 201 }), "Saved.")
    ).resolves.toEqual({
      successMsg: "Saved."
    });
  });

  it("fails with the API's status, message and the user's input when the API rejects", async () => {
    const res = new Response(JSON.stringify({ detail: "Name too long!" }), { status: 400 });

    await expect(submit(input, async () => res, "Saved.")).resolves.toMatchObject({
      status: 400,
      data: { errorMsg: "Name too long!", data: { name: "x".repeat(300) } }
    });
  });

  it("fails with 502 and keeps the input when the API is unreachable", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});

    await expect(
      submit(input, async () => Promise.reject(new TypeError("fetch failed")), "Saved.")
    ).resolves.toMatchObject({ status: 502, data: { errorMsg: UNREACHABLE } });
  });
});

describe("loadOrFail", () => {
  it("turns an API 404 into the page's 404", async () => {
    await expect(
      loadOrFail(async () => Promise.reject(new ApiError(404, "Transaction with id 9 not found!")))
    ).rejects.toMatchObject({ status: 404, body: { message: "Transaction with id 9 not found!" } });
  });

  it("turns any other failure into a 502", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});

    await expect(loadOrFail(async () => Promise.reject(new Error("boom")))).rejects.toMatchObject({
      status: 502
    });
  });
});
