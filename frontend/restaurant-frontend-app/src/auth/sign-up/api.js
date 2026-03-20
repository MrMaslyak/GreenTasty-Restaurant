import { useMutation } from '@tanstack/react-query';
import { apiClient } from "../../api/client";
import { useAlert } from "../../alert/AlertContext";
import { useNavigate } from 'react-router-dom';

const signUpFetcher = async (formData) => {
  const payload = {
    firstName: formData.firstName,
    lastName: formData.lastName,
    email: formData.email,
    password: formData.password,
  };

  const { data } = await apiClient.post('/auth/sign-up', payload); return data;
};

export const useSignUp = (setError) => {
  const { showAlert } = useAlert();
  const navigate = useNavigate();

  return useMutation({
    mutationFn: signUpFetcher,
    onSuccess: (data) => {
      showAlert('Your account has been created successfully.\nPlease sign in with your details.');
      navigate('/auth/sign-in');
    },
    onError: (error) => {
      const errorMessage = error.response?.data?.message || 'Registration failed';
      console.error('API Error:', errorMessage);

      if (error.response?.status === 409 && setError) {
        setError('email', { type: 'server', message: errorMessage });
      }
    },
  });
};
