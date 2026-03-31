import {useMutation} from '@tanstack/react-query';
import {apiClient} from "../../api/client";
import {useNavigate, useLocation} from 'react-router-dom';
import {handleCookie} from "../cookieHandler";
import {useAuth} from "../AuthContext";
import Cookies from "js-cookie";
import { NAVIGATION_CONFIG } from "../../header/NavigationLinks";

const signInFetcher = async (formData) => {
  const {data} = await apiClient.post('/auth/sign-in', formData);
  return data;
};

export const useSignIn = (setError) => {
  const navigate = useNavigate();
  const location = useLocation();
  const {login} = useAuth();

  return useMutation({
    mutationFn: signInFetcher,
    onSuccess: (data) => {
      handleCookie(data, true);
      login();

      const returnUrl = location.state?.returnTo || NAVIGATION_CONFIG[Cookies.get('role') || 'GUEST'][0].path;
      const stateToPassBack = location.state || {};

      navigate(returnUrl, {state: stateToPassBack});
    },
    onError: (error) => {
      if ((error.response?.status === 401) && setError) {
        const authErrorMessage = "Incorrect email or password. Try again or create an account.";
        setError('email', {type: 'server', message: authErrorMessage});
        setError('password', {type: 'server', message: authErrorMessage});
      } else {
        const errorMessage = error.response?.data?.message || 'Something went wrong.';
        console.error('API Error:', errorMessage);
      }
    },
  });
};
