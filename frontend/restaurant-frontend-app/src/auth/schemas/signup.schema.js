import { z } from 'zod';

export const signupSchema = z.object({
  firstName: z.string()
    .min(1, 'First name is required')
    .max(50, 'First name must be up to 50 characters.')
    .regex(/^[A-Za-z\-']+$/, 'Only Latin letters, hyphens, and apostrophes are allowed.'),

  lastName: z.string()
    .min(1, 'Last name is required')
    .max(50, 'Last name must be up to 50 characters.')
    .regex(/^[A-Za-z\-']+$/, 'Only Latin letters, hyphens, and apostrophes are allowed.'),

  email: z
    .email('Invalid email address. Please ensure it follows the format: username@domain.com')
    .min(1, 'Email is required'),

  password: z.string()
    .min(8, 'Password must be 8-16 characters long')
    .max(16, 'Password must be 8-16 characters long')
    .regex(/[A-Z]/, 'At least one uppercase letter required')
    .regex(/[a-z]/, 'At least one lowercase letter required')
    .regex(/[0-9]/, 'At least one number required')
    .regex(/[^A-Za-z0-9]/, 'At least one special character required'),

  confirmPassword: z.string()
    .min(1, 'Please confirm your password')
}).refine((data) => data.password === data.confirmPassword, {
  message: "Passwords don't match.",
  path: ["confirmPassword"],
});
