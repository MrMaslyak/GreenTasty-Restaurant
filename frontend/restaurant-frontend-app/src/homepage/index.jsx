import bgImage from './background.jpg';
import dishImg from './dish.jpg';
import loc from './loc.jpg';
import locIcon from './location.svg';
import {Link} from "react-router-dom";
import {usePopularDishes, useLocations} from "./api";

const Homepage = () => {
  const {
    data: popularDishes,
    isLoading: isPopularLoading,
    isError: isPopularError
  } = usePopularDishes();

  const {
    data: locations,
    isLoading: isLocationsLoading,
    isError: isLocationsError
  } = useLocations();

  return (
    <div className="min-h-screen w-full bg-neutral-100">

      <div
        className="w-full h-[404px] bg-cover bg-center"
        style={{backgroundImage: `url(${bgImage})`}}
      >
        <div className="w-full max-w-[1440px] mx-auto h-full relative px-10">
          <div className="max-w-[500px] text-white flex flex-col gap-10 top-10 absolute">
            <h1 className="text-h1 text-green-200">Green & Tasty</h1>
            <div className='flex flex-col gap-3'>
              <p className='text-body text-neutral-0'>A network of restaurants in Tbilisi, Georgia, offering fresh,
                locally sourced dishes with a focus on health and sustainability.</p>
              <p className='text-body text-neutral-0'>Our diverse menu includes vegetarian and vegan options, crafted to
                highlight the rich flavors of Georgian cuisine with a modern twist.</p>
            </div>
            <button className="bg-green-200 w-full h-[56px] text-neutral-0 text-button py-2 px-4 rounded-lg">
              View Menu
            </button>
          </div>
        </div>
      </div>

      <div className="w-full max-w-[1440px] mx-auto flex flex-col gap-[64px] px-10 mt-16">

        <div className='flex flex-col gap-10 w-full'>
          <h2 className='text-h2 text-neutral-900'>Most Popular Dishes</h2>

          {isPopularLoading && <p className='text-body-bold'>Loading popular dishes...</p>}
          {isPopularError && <p className='text-body-bold'>Error loading dishes.</p>}

          <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
            {!isPopularLoading && (!popularDishes || popularDishes.length === 0) ?
              (<div className='text-body-bold'>The is no specialty dishes for this locations.</div>) :
              popularDishes?.map((dish) => (
                <div
                  key={dish.id}
                  className='flex flex-col justify-center gap-4 p-6 w-full max-w-[316px] justify-self-center bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)] rounded-[24px]'
                >
                  <div
                    className="w-[196px] h-[196px] self-center rounded-full overflow-hidden shrink-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]">
                    <img
                      src={dishImg}
                      alt="Fresh Strawberry Mint Salad"
                      className="w-full h-full object-cover scale-[1.07]"
                    />
                  </div>

                  <div className='flex flex-col gap-1 w-full'>
                    <p className='text-body-bold text-neutral-900'>{dish.name}</p>
                    <div className='flex justify-between'>
                      <span className='text-caption text-neutral-900'>{parseInt(dish.price)} $</span>
                      <span className='text-caption text-neutral-900'>{parseInt(dish.weight)} g</span>
                    </div>
                  </div>
                </div>
              ))}
          </div>

        </div>

        <div className='flex flex-col gap-10 w-full'>
          <h2 className='text-h2 text-neutral-900'>Locations</h2>

          {isLocationsLoading && <p className='text-body-bold'>Loading popular locations...</p>}
          {isLocationsError && <p className='text-body-bold'>Error loading locations.</p>}

          <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-8'>
            {locations?.map((location) => (
              <Link to={`/locations/${location.id}`} key={location.id}
                    className='flex flex-col w-full max-w-[432px] justify-self-center'>
                <img src={loc} alt="Location Interior" className="w-full h-[140px] rounded-t-[24px] object-cover"/>

                <div
                  className='flex flex-col gap-5 p-6 rounded-b-[24px] bg-neutral-0 shadow-[0px_0px_10px_4px_rgba(218,218,218,0.7)]'>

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

      </div>

    </div>
  );
};

export default Homepage;
