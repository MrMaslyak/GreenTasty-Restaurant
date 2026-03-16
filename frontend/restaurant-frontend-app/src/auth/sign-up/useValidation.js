import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { signupSchema } from "../../schemas/signup.schema";

export const UseValidation = () => {
  const {
    register,
    handleSubmit,
    watch,
    setError,
    formState: { errors, dirtyFields, isValid },
  } = useForm({
    resolver: zodResolver(signupSchema),
    mode: 'onChange',
    defaultValues: {
      firstName: '',
      lastName: '',
      email: '',
      password: '',
      confirmPassword: '',
    },
  });

  const passwordValue = watch('password') || '';

  const passwordRequirements = [
    { text: "At least one uppercase letter required", isValid: /[A-Z]/.test(passwordValue) },
    { text: "At least one lowercase letter required", isValid: /[a-z]/.test(passwordValue) },
    { text: "At least one number required", isValid: /[0-9]/.test(passwordValue) },
    { text: "At least one special character required", isValid: /[^A-Za-z0-9]/.test(passwordValue) },
    { text: "Password must be 8-16 characters long", isValid: passwordValue.length >= 8 && passwordValue.length <= 16 }
  ];

  const validCount = passwordRequirements.filter(r => r.isValid).length;

  const getStrengthLabel = () => {
    if (validCount === 0) return null;
    if (validCount === 5) return { label: 'Strong', color: 'text-green-200', dot: 'bg-green-200' };
    if (validCount >= 2) return { label: 'Medium', color: 'text-orange-400', dot: 'bg-orange-400' };
    return { label: 'Weak', color: 'text-red-400', dot: 'bg-red-400' };
  };

  const strength = getStrengthLabel();

  return {
    register,
    handleSubmit,
    errors,
    dirtyFields,
    passwordRequirements,
    strength,
    isValid,
    setError,
  };
};
