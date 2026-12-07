export function signupError({ fullName, email, password, confirmPassword }) {
  if (!fullName.trim() || !email.trim()) return 'Enter your full name and email.';
  if (!password.trim() || [...password].length < 14 || new TextEncoder().encode(password).length > 72) {
    return 'Use a password with at least 14 characters and at most 72 UTF-8 bytes.';
  }
  if (password !== confirmPassword) return 'Passwords do not match.';
  return '';
}
