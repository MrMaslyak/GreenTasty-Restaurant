import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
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
import ProtectedRoute from "./auth/ProtectedRoute";
import MenuPage from "./menuPage";
import Alert from "./alert";
import { AlertProvider } from "./alert/AlertContext";
import AdminReportsPage from "./reservationsPage/admin";
import WaiterReservationsPage from "./reservationsPage/waiter/WaiterReservationsPage";
import CustomerReservationsPage from "./reservationsPage/customer/CustomerReservationsPage";
import AdminMenuPage from "./reservationsPage/admin/AdminMenuPage";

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
                  <Route path='/reservations' element={<CustomerReservationsPage/>}/>
                  <Route path='/waiter/reservations' element={<WaiterReservationsPage/>}/>
                  <Route path='/admin/reports' element={<AdminReportsPage/>}/>
                  <Route path='/admin/menu' element={<AdminMenuPage/>}/>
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
        </AlertProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}

export default App;
