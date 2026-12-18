import { describe, expect, it } from 'vitest';
import { emailProblem, passwordProblem, phoneProblem, splitName } from './validation';

describe('account field checks', () => {
  it('follows the backend password policy', () => {
    expect(passwordProblem('Good1pass')).toBeNull();
    expect(passwordProblem('short')).not.toBeNull();
    expect(passwordProblem('Waytoolong1234')).not.toBeNull();
    expect(passwordProblem('nouppercase1')).not.toBeNull();
    expect(passwordProblem('NoDigitsHere')).not.toBeNull();
    expect(passwordProblem('')).toBe('Enter a password.');
  });

  it('checks email and phone', () => {
    expect(emailProblem('a@b.in')).toBeNull();
    expect(emailProblem('a@b')).not.toBeNull();
    expect(phoneProblem('+91 98765 43210')).toBeNull();
    expect(phoneProblem('12345')).not.toBeNull();
    expect(phoneProblem('', false)).toBeNull();
    expect(phoneProblem('', true)).not.toBeNull();
  });

  it('splits a full name', () => {
    expect(splitName('  Asha  Rani Verma ')).toEqual({ firstName: 'Asha', lastName: 'Rani Verma' });
    expect(splitName('Asha')).toEqual({ firstName: 'Asha', lastName: '' });
  });
});
