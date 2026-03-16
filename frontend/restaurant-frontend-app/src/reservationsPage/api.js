import {apiClient} from "../api/client";
import { useQuery } from '@tanstack/react-query';

const getReservations = async () => {
  const { data } = await apiClient.get('/reservations');
  return data.reservations;
};

export const useReservations = () => {
  return useQuery({
    queryKey: ['reservations'],
    queryFn: getReservations,
  });
};
