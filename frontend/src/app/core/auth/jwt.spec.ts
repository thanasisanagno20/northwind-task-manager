import { decodeJwtPayload } from './jwt';

function encode(payload: object): string {
  const bytes = new TextEncoder().encode(JSON.stringify(payload));
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
}

describe('decodeJwtPayload', () => {
  it('decodes base64url payloads including non-ASCII names', () => {
    const token = `header.${encode({ name: 'Αλίκη Müller', realm_access: { roles: ['assigner'] } })}.sig`;

    expect(decodeJwtPayload(token)).toEqual({
      name: 'Αλίκη Müller',
      realm_access: { roles: ['assigner'] },
    });
  });

  // 'bnVsbA' is base64url for the JSON literal null.
  it.each([null, undefined, '', 'no-dots', 'a.%%%.c', 'a.bnVsbA.c'])(
    'returns null for %s',
    (token) => {
      expect(decodeJwtPayload(token)).toBeNull();
    },
  );
});
