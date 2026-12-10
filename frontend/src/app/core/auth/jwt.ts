/**
 * Decodes the payload of a JWT without verifying it. Used only to read display hints (role,
 * name) on the client; the backend verifies every token it receives.
 *
 * @returns the payload object, or `null` if the token is missing or malformed
 */
export function decodeJwtPayload(token: string | null | undefined): Record<string, unknown> | null {
  // A JWT looks like header.payload.signature; we want the middle part (index 1).
  const payload = token?.split('.')[1];
  // Condition: !payload.
  if (!payload) {
    // Gives back null.
    return null;
  }
  // Start of a block where an error is handled.
  try {
    // JWTs use "base64url" (- and _ instead of + and /); convert to normal base64 so atob() understands it.
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
    // base64 text length must be a multiple of 4; add the missing "=" padding.
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    // atob gives a binary string; turn each character into a byte...
    const bytes = Uint8Array.from(atob(padded), (c) => c.charCodeAt(0));
    // ...then decode the bytes as UTF-8 text (so names with accents or Greek letters survive) and parse the JSON.
    const parsed: unknown = JSON.parse(new TextDecoder().decode(bytes));
    // Accept only a JSON object (not a number, string, array-of-nothing, or null).
    return typeof parsed === 'object' && parsed !== null
      ? (parsed as Record<string, unknown>)
      : // Alternative value of the conditional expression.
        null;
    // Handle the error here.
  } catch {
    // Any decoding or parsing error means "not a usable token".
    return null;
  }
}
