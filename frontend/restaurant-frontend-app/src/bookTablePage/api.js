import {apiClient} from "../api/client";
import {useMutation, useQuery, useQueryClient} from '@tanstack/react-query';

const getSelectOptions = async () => {
  const {data} = await apiClient.get('/locations/select-options');
  return data.locations;
};

export const useSelectOptions = () => {
  return useQuery({
    queryKey: ['selectOptions'],
    queryFn: getSelectOptions,
  });
};

export const getAvailableTables = async (params) => {
  const {data} = await apiClient.get('/bookings/tables', {params});
  return data.tables;
};

export const useAvailableTables = (params) => {
  return useQuery({
    queryKey: ['availableTables', params],
    queryFn: () => getAvailableTables(params),
  });
};

export const useCreateBooking = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (formData) => {
      const {data} = await apiClient.post('/bookings/client', formData);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({queryKey: ['availableTables']});
    }
  })
};

export const useDeleteBooking = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (id) => {
      await apiClient.delete(`/reservations/${id}`);
    },
    onSuccess: async () => {
      console.log('Successfully deleted booking');
      queryClient.invalidateQueries({queryKey: ['availableTables']});
    },
    onError: (error) => {
      console.log(error);
    }
  })
};

export const useUpdateBooking = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({id, formData}) => {
      const {data} = await apiClient.patch(`/reservations/${id}`, formData);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({queryKey: ['availableTables']});
      queryClient.invalidateQueries({queryKey: ['reservations']});
    }
  });
};
