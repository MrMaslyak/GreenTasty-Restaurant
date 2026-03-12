import {apiClient} from "../api/client";
import { useQuery } from '@tanstack/react-query';

const getSpecialityDishes = async (id) => {
  const { data } = await apiClient.get(`/locations/${id}/speciality-dishes`);
  return data.dishes;
};

export const useSpecialityDishes = (id) => {
  return useQuery({
    queryKey: ['specialityDishes', id],
    queryFn: () => getSpecialityDishes(id),
    enabled: !!id,
  });
};

export const useFeedbacks = (id, params) => {
  return useQuery({
    queryKey: ['feedbacks', id, params],
    queryFn: async () => {
      const { data } = await apiClient.get(`/locations/${id}/feedbacks`, { params });
      return data;
    },
    enabled: !!id,
  });
};
