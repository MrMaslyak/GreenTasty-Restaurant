import { apiClient } from "../api/client";
import { useQuery } from '@tanstack/react-query';

export const usePopularDishes = () => {
  return useQuery({
    queryKey: ['popularDishes'],
    queryFn: async () => {
      const { data } = await apiClient.get('/dishes/popular');
      return data.dishes;
    },
  });
};

export const useLocations = () => {
  return useQuery({
    queryKey: ['locations'],
    queryFn: async () => {
      const { data } = await apiClient.get('/locations');
      return data.locations;
    },
  });
};
