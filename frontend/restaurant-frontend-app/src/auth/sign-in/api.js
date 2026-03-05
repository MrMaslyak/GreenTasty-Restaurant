import { useMutation } from '@tanstack/react-query';
import { apiClient } from "../../api/client";
import { useNavigate } from 'react-router-dom';
import { handleCookie } from "../cookieHandler";
import {useAuth} from "../AuthContext";

const signInFetcher = async (formData) => {
  const { data } = await apiClient.post('/auth/sign-in', formData);
  return data;
};

export const useSignIn = (setError) => {
  const navigate = useNavigate();
  const { login } = useAuth();

  return useMutation({
    mutationFn: signInFetcher,
    onSuccess: (data) => {
      handleCookie(data, true);
      login();
      navigate('/');
    },
    onError: (error) => {
      if ((error.response?.status === 422 || error.response?.status === 404) && setError) {
        const authErrorMessage = "Incorrect email or password. Try again or create an account.";
        setError('email', { type: 'server', message: authErrorMessage });
        setError('password', { type: 'server', message: authErrorMessage });
      } else {
        const errorMessage = error.response?.data?.message || 'Something went wrong.';
        console.error('API Error:', errorMessage);
      }
    },
  });
};
