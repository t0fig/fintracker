import { readJson } from "#lib/utils/apiError.ts";
import { post } from "#lib/utils/requestHelpers.ts";
import type { BankCheck, BankMapping, BankPreview, BankResult } from "#lib/utils/bankImport.ts";

export const previewBank = async (
  content: string,
  separator: string | undefined,
  headerRow: number | null | undefined,
  accessToken: string,
  useSaved = true
): Promise<BankPreview> =>
  readJson(
    await post(
      "/imports/bank/preview",
      { content, separator, header_row: headerRow ?? null, use_saved: useSaved },
      accessToken
    )
  );

export const importBank = async (
  content: string,
  mapping: BankMapping,
  accessToken: string
): Promise<BankResult> => readJson(await post("/imports/bank", { content, mapping }, accessToken));

export const checkBank = async (
  content: string,
  mapping: BankMapping,
  accessToken: string
): Promise<BankCheck> =>
  readJson(await post("/imports/bank/check", { content, mapping }, accessToken));
