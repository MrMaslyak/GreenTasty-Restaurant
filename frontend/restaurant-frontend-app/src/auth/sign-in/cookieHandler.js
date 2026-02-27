import Cookies from 'js-cookie';

export const handleCookie = (data) => {
  const cookieOptions = {
    secure: true,
    sameSite: 'strict',
    expires: 7
  };

  Cookies.set('accessToken', data.accessToken, cookieOptions);
  Cookies.set('idToken', data.idToken, cookieOptions);
  Cookies.set('refreshToken', data.refreshToken, cookieOptions);
  Cookies.set('role', data.role, cookieOptions);
  Cookies.set('username', data.username, cookieOptions);
};
