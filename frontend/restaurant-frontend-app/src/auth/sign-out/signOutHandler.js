import Cookies from 'js-cookie';

const isSecure = window.location.protocol === 'https:';

export const handleSignOut = () => {
  const cookieOptions = {
    secure: isSecure,
    sameSite: 'strict'
  };

  Cookies.remove('accessToken', cookieOptions);
  Cookies.remove('idToken', cookieOptions);
  Cookies.remove('refreshToken', cookieOptions);
  Cookies.remove('role', cookieOptions);
  Cookies.remove('username', cookieOptions);

  window.location.href = '/auth/sign-in';
};
