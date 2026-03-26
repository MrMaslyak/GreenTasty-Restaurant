import { apiClient } from "../api/client";
import { useQuery } from '@tanstack/react-query';

export const useMenu = (params) => {
  return useQuery({
    queryKey: ['menu', params],
    queryFn: async () => {
      const { data } = await apiClient.get('/main/menu', { params });
      return data.dishes;
    },
  });
};

export const useDishDetails = (id, modalIsOpen) => {
  return useQuery({
    queryKey: ['dishDetails', id, modalIsOpen],
    queryFn: async () => {
      const { data } = await apiClient.get(`/main/menu/${id}`);
      return data;
    },
    enabled: !!modalIsOpen,
  });
};
