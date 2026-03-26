import { apiClient } from "../api/client";
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

export const useReservations = (params) => {
  return useQuery({
    queryKey: ['reservations', params],
    queryFn: async () => {
      const { data } = await apiClient.get('/reservations', { params });
      return data.reservations;
    },
  });
};

export const useCustomerSearch = (searchQuery) => {
  return useQuery({
    queryKey: ['customerSearch', searchQuery],
    queryFn: async () => {
      const { data } = await apiClient.get(`/customers/options?search=${searchQuery}`);
      return data;
    },
    enabled: searchQuery.length >= 3,
    staleTime: 0,
  });
};

export const useCreateWaiterReservation = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (formData) => {
      const { data } = await apiClient.post('/bookings/waiter', formData);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['reservations'] });
    }
  })
};
