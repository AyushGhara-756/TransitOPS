package in.th.transitops.entity;

import in.th.transitops.enums.Roles;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

@Document(collection = "users")
@Getter
@Setter
@NoArgsConstructor
public class Users implements UserDetails {

    @Id
    private long id;

    private String name;

    @Indexed(unique = true)
    private String email;

    private String password;

    private Roles role;

    @Indexed
    private long companyId;

    @DocumentReference
    private Company company;

    public void setCompany(Company company) {
        this.company = company;
        this.companyId = company != null ? company.getId() : 0L;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.singleton(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getUsername() {
        return email;
    }
}
