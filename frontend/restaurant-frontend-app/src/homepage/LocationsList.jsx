import { Link } from "react-router-dom";
import { useLocations } from "./api";
import locIcon from './location.svg';
import ListLoader from "../menuPage/ListLoader";

const LocationsList = () => {
  const { data, isLoading, isError } = useLocations();

  if (isError) {
    return (<p className='text-body-bold'>Error loading locations.</p>);
  }

  return (
    <div className='flex flex-col gap-10 w-full'>
      <h2 className='text-h2 text-neutral-900'>Locations</h2>

      {isLoading && <ListLoader height={'min-h-[256px]'} />}
      <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
        {data?.map((location) => (
          <Link to={`/locations/${location.id}`} key={location.id}
                className='flex flex-col w-full max-w-[432px] justify-self-center'>
            <img src={location.imageUrl} alt="Location Interior"
                 className="w-full h-[140px] rounded-t-[24px] object-cover"/>

            <div
              className='flex flex-col gap-5 p-6 rounded-b-[24px] bg-neutral-0 shadow-neutral-card'>

              <div className='flex items-center gap-2'>
                <img src={locIcon} alt="Location Icon" className='h-4 w-4'/>
                <span className='text-body-bold'>{location.address}</span>
              </div>

              <div className='flex w-full justify-between text-body-bold'>
                <div className='flex items-center gap-2'>
                  <span>Total capacity:</span>
                  <span>{parseInt(location.totalCapacity)} tables</span>
                </div>

                <div className='flex items-center gap-2'>
                  <span>Average occupancy:</span>
                  <span>{parseInt(location.averageOccupancy)}%</span>
                </div>
              </div>

            </div>
          </Link>
        ))}
      </div>
    </div>
  );
};

export default LocationsList;
