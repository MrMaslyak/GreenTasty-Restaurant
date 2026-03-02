import { useMutation } from '@tanstack/react-query';
import { apiClient } from "../../api/client";
import { handleSignOut } from "./signOutHandler";

const signOutFetcher = async () => {
  await apiClient.post('/auth/sign-out');
};

export const useSignOut = () => {
  return useMutation({
    mutationFn: signOutFetcher,
    onSuccess: () => {
      handleSignOut();
    },
    onError: (error) => {
      if (error.response?.status === 401) {
        const signOutErrorMessage = 'You are not logged in to use this route.';
        console.error('API Error:', signOutErrorMessage);
      } else {
        const signOutErrorMessage = 'Something went wrong during signing out. Try again.';
        console.error('API Error:', signOutErrorMessage);
      }
    },
  });
};
