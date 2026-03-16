import { z } from "zod";

export const signInSchema = z.object({
  email: z.email('Please enter a valid email address (e.g. username@domain.com).')
    .trim()
    .min(1, 'Email address is required. Please enter your email to continue.'),

  password: z.string()
    .min(1, 'Password is required. Please enter your password to continue.'),
});
