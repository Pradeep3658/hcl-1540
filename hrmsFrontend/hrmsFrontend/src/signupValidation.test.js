import { describe, expect, it } from 'vitest';
import { signupError } from './signupValidation.js';

const valid = { fullName: 'Example Person', email: 'owner@example.invalid', password: 'valid example pass', confirmPassword: 'valid example pass' };
describe('signup validation', () => {
  it('accepts matching passphrases', () => expect(signupError(valid)).toBe(''));
  it('rejects mismatched passwords', () => expect(signupError({ ...valid, confirmPassword: 'different passphrase' })).toMatch(/do not match/));
  it('checks the BCrypt byte limit for Unicode passwords', () => {
    const password = String.fromCodePoint(0x1F512).repeat(19);
    expect(signupError({ ...valid, password, confirmPassword: password })).toMatch(/72 UTF-8 bytes/);
  });
});
