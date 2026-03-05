import {apiClient} from "../api/client";
import { useQuery } from '@tanstack/react-query';

const getPopularDishes = async () => {
  const { data } = await apiClient.get('/dishes/popular');
  return data;
};

const getLocations = async () => {
  const { data } = await apiClient.get('/locations');
  return data;
}

export const usePopularDishes = () => {
  return useQuery({
    queryKey: ['popularDishes'],
    queryFn: getPopularDishes,
  });
};

export const useLocations = () => {
  return useQuery({
    queryKey: ['locations'],
    queryFn: getLocations,
  });
};
