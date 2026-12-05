package com.locationtracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import com.locationtracker.dto.LocationUpdateResponse;
import com.locationtracker.model.User;
import com.locationtracker.model.UserLocation;
import com.locationtracker.repository.UserLocationRepository;
import com.locationtracker.repository.UserRepository;
import com.locationtracker.security.AuthenticatedUser;
import com.locationtracker.service.FriendService;
import com.locationtracker.service.LocationService;

// Same annotations as ApiIntegrationTest so both share one cached Spring context and database.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LocationServiceTest {

    @Autowired private LocationService locationService;
    @Autowired private FriendService friendService;
    @Autowired private UserRepository userRepository;
    @Autowired private UserLocationRepository userLocationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void latestLocationOverwritesPreviousOne() {
        User user = newUser("loc_user");
        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getName(), user.getEmail());

        locationService.saveLocation(principal, 25.43, 81.84);
        LocationUpdateResponse update = locationService.saveLocation(principal, 22.31, 73.18);

        UserLocation stored = userLocationRepository.findById(user.getId()).orElseThrow();
        assertThat(stored.getLatitude()).isEqualTo(22.31);
        assertThat(stored.getLongitude()).isEqualTo(73.18);
        assertThat(update.userId()).isEqualTo(user.getId().toString());
        assertThat(update.coordinate().latitude()).isEqualTo(22.31);
    }

    @Test
    void onlyAcceptedFriendsAreReturnedForBroadcast() {
        User sender = newUser("bc_sender");
        User friend = newUser("bc_friend");
        User pending = newUser("bc_pending");

        friendService.sendFriendRequest(sender.getId(), friend.getId());
        friendService.acceptFriendRequest(sender.getId(), friend.getId());
        friendService.sendFriendRequest(sender.getId(), pending.getId());

        assertThat(friendService.getFriendIds(sender.getId())).containsExactly(friend.getId());
        assertThat(friendService.getFriendIds(friend.getId())).containsExactly(sender.getId());
        assertThat(friendService.getFriendIds(pending.getId())).isEmpty();
    }

    private User newUser(String userName) {
        return userRepository.save(new User(userName, userName + "_" + UUID.randomUUID().toString().substring(0, 8),
                userName + "@example.com", passwordEncoder.encode("Secret@123")));
    }
}
