import { Navigate, Outlet } from 'react-router-dom';
import Cookies from 'js-cookie';

const GuestRoute = () => {
  const isAuthenticated = !!Cookies.get('refreshToken');

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
};

export default GuestRoute;
