import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { signInSchema } from "../../schemas/signin.schema";

export const UseValidation = () => {
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, dirtyFields, isValid },
  } = useForm({
    resolver: zodResolver(signInSchema),
    mode: 'onChange',
    defaultValues: {
      email: '',
      password: '',
    },
  });

  return {
    register,
    handleSubmit,
    errors,
    dirtyFields,
    isValid,
    setError,
  };
};
