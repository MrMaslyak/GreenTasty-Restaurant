import { useMutation } from '@tanstack/react-query';
import { apiClient } from "../../api/client";
import { handleSignOut } from "./signOutHandler";
import {useAuth} from "../AuthContext";

const signOutFetcher = async () => {
  await apiClient.post('/auth/sign-out');
};

export const useSignOut = () => {
  const { logout } = useAuth();

  return useMutation({
    mutationFn: signOutFetcher,
    onSettled: () => {
      logout();
      handleSignOut();
    },
    onError: (error) => {
      if (error.response?.status === 401) {
        console.warn('Token is invalid. Signing out locally. ');
        logout();
        handleSignOut();
      } else {
        const signOutErrorMessage = 'Something went wrong during signing out. Try again.';
        console.error('API Error:', signOutErrorMessage);
      }
    },
  });
};
