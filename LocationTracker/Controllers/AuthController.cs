using LocationTracker.Data;
using LocationTracker.Dtos;
using LocationTracker.Models;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.IdentityModel.Tokens;
using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;

namespace LocationTracker.Controllers
{
    [Route("api/[controller]")]
    [ApiController]
    public class AuthController : ControllerBase
    {
        private readonly AppDbContext _context;
        private readonly IConfiguration _config;
        private readonly ILogger<AuthController> _logger;
        public AuthController(AppDbContext context, IConfiguration config, ILogger<AuthController> logger)
        {
            _context = context;
            _config = config;
            _logger = logger;
        }

        [HttpPost("register")]
        public async Task<IActionResult> Register([FromBody] RegisterRequest request)
        {
            var name = request.Name.Trim();
            var userName = request.UserName.Trim();
            var email = request.Email.Trim().ToLowerInvariant();

            if (string.IsNullOrWhiteSpace(name) || string.IsNullOrWhiteSpace(userName))
            {
                return BadRequest(new { message = "Name and user name are required" });
            }

            try
            {
                if (await _context.Users.AnyAsync(u => u.Email.ToLower() == email))
                {
                    return BadRequest(new { message = "Email already in use" });
                }
                if (await _context.Users.AnyAsync(u => u.UserName == userName))
                {
                    return BadRequest(new { message = "Try different user name" });
                }
                var user = new User
                {
                    Name = name,
                    UserName = userName, // was missing: Users.UserName is NOT NULL + unique, so the insert failed
                    Email = email,
                    PasswordHash = BCrypt.Net.BCrypt.HashPassword(request.Password)
                };
                _context.Users.Add(user);
                await _context.SaveChangesAsync();
                return Ok(new { message = "User registered" });
            }
            catch (DbUpdateException ex)
            {
                // e.g. two sign-ups racing for the same user name hit the unique index
                _logger.LogError(ex, "Failed to save new user {UserName}", userName);
                return Conflict(new { message = "Could not create the account. The user name may already be taken." });
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Unexpected error while registering {UserName}", userName);
                return StatusCode(500, new { message = "Registration failed. Please try again." });
            }
        }
        [HttpPost("login")]
        public async Task<IActionResult> Login([FromBody] LoginRequest request)
        {
            try
            {
                var email = request.Email.Trim().ToLowerInvariant();
                var user = await _context.Users.FirstOrDefaultAsync(u => u.Email.ToLower() == email);
                if (user == null || !BCrypt.Net.BCrypt.Verify(request.Password, user.PasswordHash))
                    return Unauthorized(new { message = "Invalid credentials" });
                var token = GenerateJwt(user);
                return Ok(new AuthResponse
                {
                    Token = token,
                    Name = user.Name,
                    UserId = user.Id
                });
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Unexpected error during login");
                return StatusCode(500, new { message = "Login failed. Please try again." });
            }
        }
        private string GenerateJwt(User user)
        {
            var claims = new[]
            {
                new Claim(ClaimTypes.NameIdentifier, user.Id.ToString()),
                new Claim(ClaimTypes.Name, user.Name),
                new Claim(ClaimTypes.Email, user.Email)
            };
            var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(_config["Jwt:Key"]!));
            var creds = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);

            var token = new JwtSecurityToken(
            issuer: _config["Jwt:Issuer"],
            audience: _config["Jwt:Audience"],
            claims: claims,
            expires: DateTime.UtcNow.AddYears(1),
            signingCredentials: creds);

            return new JwtSecurityTokenHandler().WriteToken(token);
        }
    }
}
