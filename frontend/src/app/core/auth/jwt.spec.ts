// The function under test.
import { decodeJwtPayload } from './jwt';

// Test helper: builds the base64url text a real token would carry for this payload.
function encode(payload: object): string {
  // Convert the JSON to UTF-8 bytes so non-ASCII letters survive.
  const bytes = new TextEncoder().encode(JSON.stringify(payload));
  // btoa gives standard base64; base64url swaps + and / for - and _ and drops the = padding.
  return (
    btoa(String.fromCharCode(...bytes))
      // Replace characters (URL-safe base64).
      .replace(/\+/g, '-')
      // Replace characters (URL-safe base64).
      .replace(/\//g, '_')
      // Replace characters (URL-safe base64).
      .replace(/=+$/, '')
  );
}

// describe groups related tests; each it() is one test case.
describe('decodeJwtPayload', () => {
  // Test: decodes base64url payloads including non-ASCII names.
  it('decodes base64url payloads including non-ASCII names', () => {
    // A JWT is header.payload.signature; only the middle part matters for decoding.
    const token = `header.${encode({ name: 'Αλίκη Müller', realm_access: { roles: ['assigner'] } })}.sig`;

    // toEqual compares the decoded object with the expected one, field by field.
    expect(decodeJwtPayload(token)).toEqual({
      // Property name: 'Αλίκη Müller'.
      name: 'Αλίκη Müller',
      realm_access: { roles: ['assigner'] },
    });
  });

  // 'bnVsbA' is base64url for the JSON literal null.
  // it.each runs the same test once per bad input: every one must give null instead of throwing.
  it.each([null, undefined, '', 'no-dots', 'a.%%%.c', 'a.bnVsbA.c'])(
    'returns null for %s',
    (token) => {
      // Checks that decodeJwtPayload(token) is null.
      expect(decodeJwtPayload(token)).toBeNull();
    },
  );
});
