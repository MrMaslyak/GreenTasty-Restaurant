import axios from 'axios';
import Cookies from "js-cookie";
import { handleCookie } from "../auth/cookieHandler";
import { handleSignOut } from "../auth/sign-out/signOutHandler";

const baseURL = process.env.REACT_APP_API_URL;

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

apiClient.interceptors.request.use(
  (config) => {
    const isSignOut = config.url.includes('/auth/sign-out');
    const token = Cookies.get(isSignOut ? 'idToken' : 'accessToken');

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

    if (error.response?.status === 401 && !originalRequest._retry) {

      if (
        originalRequest.url.includes('/auth/refresh') ||
        originalRequest.url.includes('/auth/sign-out')
      ) {
        return Promise.reject(error);
      }

      if (isRefreshing) {
        return new Promise(function(resolve, reject) {
          failedQueue.push({ resolve, reject });
        }).then(token => {
          originalRequest.headers['Authorization'] = 'Bearer ' + token;
          return apiClient(originalRequest);
        }).catch(err => {
          return Promise.reject(err);
        });
      }

      originalRequest._retry = true;
      isRefreshing = true;

      const refreshToken = Cookies.get('refreshToken');

      if (!refreshToken) {
        return Promise.reject(error);
      }

      try {
        const { data } = await axios.post(`${baseURL}/auth/refresh`, {
          refreshToken: refreshToken
        });

        handleCookie(data);

        originalRequest.headers['Authorization'] = `Bearer ${data.accessToken}`;

        processQueue(null, data.accessToken);

        return apiClient(originalRequest);

      } catch (refreshError) {
        processQueue(refreshError, null);

        const status = refreshError.response?.status;

        if (status === 401) {
          console.warn('Refresh token is invalid. Logging out...');
          handleSignOut();
        }

        return Promise.reject(refreshError);
      } finally {
        isRefreshing = false;
      }
    }

    return Promise.reject(error);
  }
);
