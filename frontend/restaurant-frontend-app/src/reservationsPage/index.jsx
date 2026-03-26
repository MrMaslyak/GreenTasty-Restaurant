import banner from './banner.png'
import logoIcon from './logoIcon.svg';
import Cookies from "js-cookie";
import CustomerReservationsList from "./CustomerReservationsList";
import WaiterReservationsList from "./WaiterReservationsList";
import useReservationActions from "./useReservationActions";

const ReservationsPage = () => {
  const { formatUserType } = useReservationActions();

  const username = Cookies.get('username');
  const role = formatUserType(Cookies.get('role'));

  return (
    <div className="min-h-[calc(100vh-108px)] w-full bg-neutral-100 flex flex-col">
      <div
        className="w-full h-[104px] bg-cover bg-center relative opacity-70 flex items-center justify-between px-[40px]"
        style={{ backgroundImage: `url(${banner})` }}
      >
        <h2 className='text-h2 text-neutral-0'>Hello, {username} ({role})</h2>
        <img src={logoIcon} alt="Logo Icon"/>
      </div>

      {role === 'Customer' && (
        <CustomerReservationsList/>
      )}

      {role === 'Waiter' && (
        <WaiterReservationsList/>
      )}
    </div>
  );
};

export default ReservationsPage;
