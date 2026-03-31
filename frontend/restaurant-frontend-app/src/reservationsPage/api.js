import { apiClient } from "../api/client";
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAlert } from "../alert/AlertContext";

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
  });
};

export const useGetFeedback = (reservationId, options = {}) => {
  return useQuery({
    queryKey: ['feedback', reservationId],
    queryFn: async () => {
      const { data } = await apiClient.get(`/feedbacks/reservations/${reservationId}`);
      return data;
    },
    ...options,
  });
};

export const useLeaveFeedback = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (payload) => {
      const { data } = await apiClient.post('/feedbacks', payload);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['reservations'] });
    }
  });
};

export const useUpdateFeedback = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ id, payload }) => {
      const { data } = await apiClient.patch(`/feedbacks/${id}`, payload);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['reservations'] });
    }
  });
};

export const useWaiterDetails = (id) => {
  return useQuery({
    queryKey: ['waiter', id],
    queryFn: async () => {
      const { data } = await apiClient.get(`/details/waiter/${id}`);
      return data;
    },
    enabled: !!id,
  });
};

export const useGetAdminReport = (params) => {
  return useQuery({
    queryKey: ['adminReport', params],
    queryFn: async () => {
      const { data } = await apiClient.get(`/report`, { params });
      return data.report;
    },
    enabled: !!params,
  });
};

export const useDownloadAdminReport = () => {
  return useMutation({
    mutationFn: async (payload) => {
      const { data } = await apiClient.post(`/report`, payload);
      return data;
    }
  });
};

export const useUpdateStaticMenu = () => {
  const { showAlert } = useAlert()

  return useMutation({
    mutationFn: async () => {
      const { data } = await apiClient.post(`/main/menu/static`);
      return data;
    },
    onSuccess: () => {
      showAlert("Static Menu has been updated successfully.");
    },
  });
};