import Cookies from 'js-cookie';

export const handleSignOut = () => {
  const cookieOptions = {
    secure: true,
    sameSite: 'strict'
  };

  Cookies.remove('accessToken', cookieOptions);
  Cookies.remove('idToken', cookieOptions);
  Cookies.remove('refreshToken', cookieOptions);
  Cookies.remove('role', cookieOptions);
  Cookies.remove('username', cookieOptions);
};
