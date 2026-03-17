import { apiClient } from "../api/client";
import { useQuery } from '@tanstack/react-query';

export const useReservations = () => {
  return useQuery({
    queryKey: ['reservations'],
    queryFn: async () => {
      const { data } = await apiClient.get('/reservations');
      return data.reservations;
    },
  });
};
