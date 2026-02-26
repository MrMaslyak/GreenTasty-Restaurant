import { Outlet } from 'react-router-dom';
import FormTemplate from './template';

const AuthLayout = () => {
  return (
    <FormTemplate>
      <Outlet />
    </FormTemplate>
  );
};

export default AuthLayout;
