import {apiClient} from "../api/client";
import { useQuery } from '@tanstack/react-query';

const getPopularDishes = async () => {
  const { data } = await apiClient.get('/dishes/popular');
  return data.dishes;
};

const getLocations = async () => {
  const { data } = await apiClient.get('/locations');
  return data.locations;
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
