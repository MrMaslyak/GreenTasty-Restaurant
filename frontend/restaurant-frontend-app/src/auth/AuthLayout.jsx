import { Outlet } from 'react-router-dom';
import AuthFormTemplate from './AuthFormTemplate';

const AuthLayout = () => {
  return (
    <AuthFormTemplate>
      <Outlet />
    </AuthFormTemplate>
  );
};

export default AuthLayout;
