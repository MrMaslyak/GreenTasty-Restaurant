import {apiClient} from "../api/client";
import {useQuery} from '@tanstack/react-query';

const getSelectOptions = async () => {
  const {data} = await apiClient.get('/locations/select-options');
  return data;
};

export const useSelectOptions = () => {
  return useQuery({
    queryKey: ['selectOptions'],
    queryFn: getSelectOptions,
  });
};

export const useAvailableTables = (params) => {
  return useQuery({
    queryKey: ['availableTables', params],
    queryFn: async () => {
      const {data} = await apiClient.get('/bookings/tables', {params});
      return data;
    },
  });
};
