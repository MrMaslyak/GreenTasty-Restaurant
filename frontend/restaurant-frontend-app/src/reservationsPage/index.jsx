import banner from './banner.png'
import logoIcon from './logoIcon.svg';
import Cookies from "js-cookie";
import emptyList from './emptyList.png';
import { Link } from "react-router-dom";
import { useReservations } from "./api";
import CustomerReservationModal from "../bookTablePage/CustomerReservationModal";
import CustomerReservationsList from "./CustomerReservationsList";
import useReservationActions from "./useReservationActions";
import WaiterReservationsList from "./WaiterReservationsList";
import ListLoader from "../menuPage/ListLoader";

const ReservationsPage = () => {
  const username = Cookies.get('username');
  const role = Cookies.get('role').charAt(0) + Cookies.get('role').slice(1, Cookies.get('role').length).toLowerCase();
  const { data, isLoading, isError } = useReservations();
  const { editingReservation, handleCancel, handleEdit, closeEdit } = useReservationActions();

  return (
    <div className="min-h-[calc(100vh-108px)] w-full bg-neutral-100 flex flex-col">
      <div
        className="w-full h-[104px] bg-cover bg-center relative opacity-70 flex items-center justify-between px-[40px]"
        style={{ backgroundImage: `url(${banner})` }}
      >
        <h2 className='text-h2 text-neutral-0'>Hello, {username} ({role})</h2>
        <img src={logoIcon} alt="Logo Icon"/>
      </div>

      {isLoading && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <ListLoader/>
        </div>
      )}

      {isError && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='text-center'>
            <h3 className='text-h3 text-red-500'>Oops, something went wrong.</h3>
            <span className='text-body'>Server is taking too long to respond. Please try again later.</span>
          </div>
        </div>
      )}

      {role === 'Customer' && !isLoading && !isError && data?.length === 0 && (
        <div className='w-full flex-1 flex items-center justify-center mt-10'>
          <div className='flex flex-col gap-10 w-[340px] items-center'>
            <img src={emptyList} alt="Empty List" className='w-[135px] h-[135px]'/>
            <div className='flex flex-col gap-4 w-full'>
              <div className='flex flex-col'>
                <h3 className='text-h3 text-center'>No Reservations</h3>
                <span className='text-body'>Looks like you haven't made any reservations yet.</span>
              </div>
              <Link to='/book'
                    className='w-full text-center bg-green-200 text-button text-neutral-0 rounded-[8px] h-10 px-4 py-2 hover:bg-green-300'>
                Book a Table
              </Link>
            </div>
          </div>
        </div>
      )}

      {role === 'Customer' && !isLoading && !isError && data?.length > 0 && (
        <CustomerReservationsList data={data} onCancel={handleCancel} onEdit={handleEdit}/>
      )}

      {role === 'Waiter' && !isLoading && !isError && data?.length > 0 && (
        <WaiterReservationsList/>
      )}

      {role === 'Customer' &&
        <CustomerReservationModal
          isOpen={!!editingReservation}
          onClose={closeEdit}
          data={editingReservation}
        />
      }
    </div>
  );
};

export default ReservationsPage;
