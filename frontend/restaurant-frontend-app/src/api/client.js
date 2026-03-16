import axios from 'axios';
import Cookies from "js-cookie";
import { handleCookie } from "../auth/cookieHandler";
import { handleSignOut } from "../auth/sign-out/signOutHandler";

const baseURL = import.meta.env.VITE_API_URL;

export const apiClient = axios.create({
  baseURL,
  headers: {
    'Content-Type': 'application/json',
  },
});

let isRefreshing = false;
let failedQueue = [];

const processQueue = (error, token = null) => {
  failedQueue.forEach(prom => {
    if (error) {
      prom.reject(error);
    } else {
      prom.resolve(token);
    }
  });
  failedQueue = [];
};

const shouldAttemptRefresh = (error, originalRequest) => {
  const is401 = error.response?.status === 401;
  const hasRefreshToken = !!Cookies.get('refreshToken');
  const isAlreadyRetrying = originalRequest._retry;

  const isIgnoredRoute = ['/auth/refresh', '/auth/sign-out'].some(route =>
    originalRequest.url?.includes(route)
  );

  return is401 && hasRefreshToken && !isAlreadyRetrying && !isIgnoredRoute;
};

apiClient.interceptors.request.use(
  (config) => {
    const token = Cookies.get('idToken');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;

    if (originalRequest.url?.includes('/auth/sign-out')) {
      handleSignOut();
      return Promise.reject(error);
    }

    if (!shouldAttemptRefresh(error, originalRequest)) {
      return Promise.reject(error);
    }

    if (isRefreshing) {
      return new Promise((resolve, reject) => {
        failedQueue.push({ resolve, reject });
      })
        .then((token) => {
          originalRequest.headers.Authorization = `Bearer ${token}`;
          return apiClient(originalRequest);
        })
        .catch((err) => Promise.reject(err));
    }

    originalRequest._retry = true;
    isRefreshing = true;

    try {
      const refreshToken = Cookies.get('refreshToken');
      const { data, status } = await axios.post(`${baseURL}/auth/refresh`, { refreshToken });

      handleCookie(data);

      originalRequest.headers.Authorization = `Bearer ${data.idToken}`;
      processQueue(null, data.idToken);

      return apiClient(originalRequest);
    } catch (refreshError) {
      processQueue(refreshError, null);

      if (refreshError.response?.status === 401) {
        handleSignOut();
      }

      return Promise.reject(refreshError);
    } finally {
      isRefreshing = false;
    }
  }
);
