import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {ReactQueryDevtools} from '@tanstack/react-query-devtools';
import {BrowserRouter, Routes, Route} from 'react-router-dom';
import AuthLayout from './auth/AuthLayout';
import SignUp from './auth/sign-up';
import SignIn from "./auth/sign-in";
import Homepage from "./homepage";
import GuestRoute from "./auth/GuestRoute";
import {AuthProvider} from "./auth/AuthContext";
import MainLayout from "./MainLayout";
import LocationPage from "./locationPage";
import ScrollToTop from "./topScroller";
import BookTablePage from "./bookTablePage";
import ReservationsPage from "./reservationsPage";
import ProtectedRoute from "./auth/ProtectedRoute";
import MenuPage from "./menuPage";
import Alert from "./alert";
import { AlertProvider } from "./alert/AlertContext";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <AlertProvider>
          <BrowserRouter>
            <ScrollToTop/>
            <Alert />

            <Routes>
              <Route element={<MainLayout/>}>
                <Route path='/' element={<Homepage/>}/>
                <Route path='/locations/:id' element={<LocationPage/>}/>
                <Route path='/book' element={<BookTablePage/>}/>
                <Route path='/menu' element={<MenuPage/>}/>

                <Route element={<ProtectedRoute/>}>
                  <Route path='/reservations' element={<ReservationsPage/>}/>
                </Route>
              </Route>

              <Route element={<GuestRoute/>}>
                <Route path='/auth' element={<AuthLayout/>}>
                  <Route path="/auth/sign-up" element={<SignUp/>}/>
                  <Route path="/auth/sign-in" element={<SignIn/>}/>
                </Route>
              </Route>
            </Routes>

          </BrowserRouter>

          <ReactQueryDevtools initialIsOpen={false}/>
        </AlertProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}

export default App;
