import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {ReactQueryDevtools} from '@tanstack/react-query-devtools';
import {BrowserRouter, Routes, Route} from 'react-router-dom';
import AuthLayout from './auth/layout';
import SignUp from './auth/sign-up';
import SignIn from "./auth/sign-in";
import Homepage from "./homepage";
import GuestRoute from "./auth/guestRoute";
import ProtectedRoute from "./auth/protectedRoute";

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
      <BrowserRouter>
        <Routes>
          <Route elememt={<GuestRoute/>}>
            <Route path='/auth' element={<AuthLayout/>}>
              <Route path="/auth/sign-up" element={<SignUp/>}/>
              <Route path="/auth/sign-in" element={<SignIn/>}/>
            </Route>
          </Route>
          <Route element={<ProtectedRoute/>}>
            <Route path='/' element={<Homepage/>}/>
          </Route>
        </Routes>
      </BrowserRouter>

      <ReactQueryDevtools initialIsOpen={false}/>
    </QueryClientProvider>
  );
}

export default App;
