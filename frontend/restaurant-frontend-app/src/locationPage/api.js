import {apiClient} from "../api/client";
import { useQuery } from '@tanstack/react-query';

const getSpecialityDishes = async (id) => {
  const { data } = await apiClient.get(`/locations/${id}/speciality-dishes`);
  return data;
};

export const useSpecialityDishes = (id) => {
  return useQuery({
    queryKey: ['specialityDishes'],
    queryFn: getSpecialityDishes(id),
  });
};
